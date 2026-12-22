package io.github.ema3901.maibi.avisos

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import io.github.ema3901.maibi.contenedor
import io.github.ema3901.maibi.core.recordatorio.Posponer
import io.github.ema3901.maibi.datos.ClaveToma
import io.github.ema3901.maibi.datos.EstadoToma
import io.github.ema3901.maibi.datos.ItemHoy
import io.github.ema3901.maibi.datos.Repositorio
import io.github.ema3901.maibi.datos.Toma
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Programa las alarmas de Maibi. Solo hay **una alarma de recordatorio a la vez**: la de la siguiente toma.
 * Cuando suena, muestra todas las tomas que ya tocaban y programa la siguiente.
 *
 * Además:
 * - **Pospuestos** ("En la noche" / "En 1 hora"): una alarma por toma. Se guardan para restaurarlos tras reiniciar.
 * - **Cierre del día** (por defecto 22:00): notificación con lo pendiente.
 * - **Fin del día lógico** (por defecto 3:00): lo pendiente queda como "no hecho".
 *
 * [reprogramar] se llama al abrir la app, después de cualquier cambio, al sonar una alarma y al reiniciar el teléfono.
 */
object Programador {

    const val ACCION_RECORDATORIO = "io.github.ema3901.maibi.alarma.RECORDATORIO"
    const val ACCION_POSPUESTO = "io.github.ema3901.maibi.alarma.POSPUESTO"
    const val ACCION_CIERRE = "io.github.ema3901.maibi.alarma.CIERRE"
    const val ACCION_FIN_DIA = "io.github.ema3901.maibi.alarma.FIN_DIA"

    private const val CODIGO_RECORDATORIO = 1001
    private const val CODIGO_CIERRE = 1002
    private const val CODIGO_FIN_DIA = 1003

    /** Cuántos días hacia adelante se busca la siguiente toma. */
    private const val DIAS_BUSQUEDA = 8L

    /** Hasta cuántos minutos atrás se avisa un recordatorio que no sonó a tiempo. */
    private const val RECUPERAR_MINUTOS = 60L

    private const val ULTIMO_AVISO = "ultimo_aviso"
    private const val ULTIMO_CIERRE = "ultimo_cierre"
    private const val PROXIMA = "proxima"
    private const val PREFIJO_POSPUESTO = "p:"

    private val formatoHora = DateTimeFormatter.ofPattern("H:mm")
    private val candado = Mutex()

    // ─────────────────────────── Permiso de alarmas exactas ───────────────────────────

    /**
     * ¿Se pueden programar alarmas exactas? Con `USE_EXACT_ALARM` (Android 13+) es automático.
     * En Android 12 el usuario puede quitarlo; si no hay permiso, las alarmas pueden llegar unos minutos tarde.
     */
    fun puedeExactas(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmas(context).canScheduleExactAlarms()

    /** Cuándo suena el siguiente recordatorio (para mostrarlo en pantalla). */
    fun proxima(context: Context): LocalDateTime? =
        prefs(context).getLong(PROXIMA, 0).takeIf { it > 0 }?.let(::aFecha)

    // ─────────────────────────── Reprogramar todo ───────────────────────────

    suspend fun reprogramar(context: Context) = candado.withLock {
        val repo = context.contenedor.repositorio
        val ajustes = repo.ajustes
        val ahora = LocalDateTime.now()
        val hoy = repo.hoy()
        val prefs = prefs(context)

        // Si el reloj se atrasó, no esperar a que vuelva a pasar la hora vieja.
        val guardado = prefs.getLong(ULTIMO_AVISO, 0)
        val registrado = if (guardado == 0L || guardado > aMilis(ahora)) ahora.also { guardarUltimoAviso(context, it) } else aFecha(guardado)
        // Recordatorios atrasados (teléfono apagado, Android retrasó la alarma) se avisan solo si son de la última hora.
        // Así, crear a las 15:00 un hábito de las 9:00 no suena de inmediato.
        val ultimo = maxOf(registrado, ahora.minusMinutes(RECUPERAR_MINUTOS))

        cerrarDiasPendientes(context, repo, hoy)

        // 1. Siguiente recordatorio.
        val siguiente = siguienteMomento(repo, hoy, ultimo)
        if (siguiente != null) {
            val cuando = if (siguiente.isAfter(ahora)) siguiente else ahora.plusSeconds(2)
            programar(context, CODIGO_RECORDATORIO, ACCION_RECORDATORIO, cuando)
            prefs.edit().putLong(PROXIMA, aMilis(cuando)).apply()
        } else {
            cancelar(context, CODIGO_RECORDATORIO, ACCION_RECORDATORIO)
            prefs.edit().remove(PROXIMA).apply()
        }

        // 2. Cierre del día: el de hoy si todavía no pasa, si no el de mañana.
        val dia = ajustes.diaLogico
        val cierreHoy = dia.momentoDe(hoy, ajustes.horaCierre)
        programar(
            context, CODIGO_CIERRE, ACCION_CIERRE,
            if (cierreHoy.isAfter(ahora)) cierreHoy else dia.momentoDe(hoy.plusDays(1), ajustes.horaCierre),
        )

        // 3. Fin del día lógico.
        programar(context, CODIGO_FIN_DIA, ACCION_FIN_DIA, dia.finDe(hoy))

        // 4. Pospuestos (por si se reinició el teléfono).
        restaurarPospuestos(context, ahora)
    }

    // ─────────────────────────── Cuando suena una alarma ───────────────────────────

    /** Muestra las tomas cuya hora ya llegó y que no se habían avisado. */
    suspend fun avisarVencidas(context: Context) = candado.withLock {
        val contenedor = context.contenedor
        val repo = contenedor.repositorio
        val ajustes = repo.ajustes
        val ahora = LocalDateTime.now()
        val guardado = prefs(context).getLong(ULTIMO_AVISO, 0).takeIf { it > 0 }?.let(::aFecha) ?: ahora.minusMinutes(1)
        val ultimo = maxOf(guardado, ahora.minusMinutes(RECUPERAR_MINUTOS))

        val vencidas = tomasConMomento(repo, repo.hoy())
            .filter { (momento, _) -> momento.isAfter(ultimo) && !momento.isAfter(ahora.plusSeconds(30)) }
        guardarUltimoAviso(context, maxOf(ahora, vencidas.maxOfOrNull { it.first } ?: ahora))

        val opcion = Posponer.opcion(ahora, ajustes.horaNoche, ajustes.diaLogico)
        for ((_, toma) in vencidas) {
            Notificaciones.mostrarToma(
                context = context,
                sonido = contenedor.sonidos.actual,
                clave = toma.clave,
                titulo = titulo(toma),
                texto = textoDe(toma),
                posponer = opcion,
                mismaHora = vencidas.size,
            )
        }
    }

    /** Vuelve a mostrar una toma pospuesta, si sigue pendiente. */
    suspend fun avisarPospuesto(context: Context, intent: Intent) {
        val clave = AccionesReceptor.leerClave(intent) ?: return
        val titulo = intent.getStringExtra(AccionesReceptor.EXTRA_TITULO).orEmpty()
        prefs(context).edit().remove(llave(clave)).apply()

        val contenedor = context.contenedor
        val repo = contenedor.repositorio
        if (!sigue(repo, clave)) return
        val ajustes = repo.ajustes
        Notificaciones.mostrarToma(
            context = context,
            sonido = contenedor.sonidos.actual,
            clave = clave,
            titulo = titulo,
            texto = "Te lo recuerdo otra vez",
            posponer = Posponer.opcion(LocalDateTime.now(), ajustes.horaNoche, ajustes.diaLogico),
        )
    }

    suspend fun avisarCierre(context: Context) {
        val repo = context.contenedor.repositorio
        val nombres = repo.pendientesDe(repo.hoy()).map { it.nombre }.distinct()
        Notificaciones.mostrarCierre(context, nombres)
    }

    // ─────────────────────────── Posponer ───────────────────────────

    fun posponer(context: Context, clave: ClaveToma, titulo: String, momento: LocalDateTime) {
        val milis = aMilis(momento)
        prefs(context).edit().putString(llave(clave), "$milis|$titulo").apply()
        programarPospuesto(context, clave, titulo, momento)
    }

    fun cancelarPospuesto(context: Context, clave: ClaveToma) {
        prefs(context).edit().remove(llave(clave)).apply()
        alarmas(context).cancel(intentPospuesto(context, clave, ""))
    }

    private fun programarPospuesto(context: Context, clave: ClaveToma, titulo: String, momento: LocalDateTime) {
        programar(context, intentPospuesto(context, clave, titulo), momento)
    }

    private fun intentPospuesto(context: Context, clave: ClaveToma, titulo: String): PendingIntent {
        val intent = Intent(context, AlarmaReceptor::class.java)
            .setAction(ACCION_POSPUESTO)
            // El "data" distinto por toma hace que cada pospuesto sea una alarma diferente.
            .setData(Uri.parse("maibi://pospuesto/" + aTexto(clave)))
        AccionesReceptor.escribirClave(intent, clave, titulo)
        return PendingIntent.getBroadcast(
            context, clave.idNotificacion, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun restaurarPospuestos(context: Context, ahora: LocalDateTime) {
        val prefs = prefs(context)
        val editor = prefs.edit()
        for ((llave, valor) in prefs.all) {
            if (!llave.startsWith(PREFIJO_POSPUESTO) || valor !is String) continue
            val clave = deTexto(llave.removePrefix(PREFIJO_POSPUESTO))
            val milis = valor.substringBefore('|').toLongOrNull()
            if (clave == null || milis == null) {
                editor.remove(llave)
                continue
            }
            val momento = aFecha(milis)
            // Si ya pasó hace mucho (por ejemplo, el teléfono estuvo apagado), se descarta.
            if (momento.isBefore(ahora.minusHours(12))) {
                editor.remove(llave)
                continue
            }
            val cuando = if (momento.isAfter(ahora)) momento else ahora.plusSeconds(5)
            programarPospuesto(context, clave, valor.substringAfter('|'), cuando)
        }
        editor.apply()
    }

    // ─────────────────────────── Cálculos ───────────────────────────

    /** Las tomas pendientes de [fecha] que tienen hora, con el momento real en que suenan. */
    private suspend fun tomasConMomento(repo: Repositorio, fecha: LocalDate): List<Pair<LocalDateTime, Toma>> {
        val dia = repo.ajustes.diaLogico
        return repo.itemsDe(fecha)
            .filterIsInstance<ItemHoy.DeCalendario>()
            .flatMap { it.tomas }
            .filter { it.estado == EstadoToma.PENDIENTE && it.hora != null }
            .map { dia.momentoDe(fecha, it.hora!!) to it }
            .sortedBy { it.first }
    }

    private suspend fun siguienteMomento(repo: Repositorio, hoy: LocalDate, despuesDe: LocalDateTime): LocalDateTime? {
        for (i in 0..DIAS_BUSQUEDA) {
            val momento = tomasConMomento(repo, hoy.plusDays(i)).map { it.first }.firstOrNull { it.isAfter(despuesDe) }
            if (momento != null) return momento
        }
        return null
    }

    /** Marca como "no hecho" lo pendiente de los días que ya terminaron (hasta 30 días atrás). */
    private suspend fun cerrarDiasPendientes(context: Context, repo: Repositorio, hoy: LocalDate) {
        val prefs = prefs(context)
        val ayer = hoy.minusDays(1)
        val ultimo = prefs.getString(ULTIMO_CIERRE, null)?.let(LocalDate::parse)
        if (ultimo == null) {
            prefs.edit().putString(ULTIMO_CIERRE, ayer.toString()).apply()
            return
        }
        if (!ultimo.isBefore(ayer)) return
        prefs.edit().putString(ULTIMO_CIERRE, ayer.toString()).apply()
        var fecha = maxOf(ultimo.plusDays(1), hoy.minusDays(30))
        while (!fecha.isAfter(ayer)) {
            repo.cerrarDia(fecha)
            fecha = fecha.plusDays(1)
        }
    }

    private suspend fun sigue(repo: Repositorio, clave: ClaveToma): Boolean =
        repo.pendientesDe(clave.efectiva).any { it.clave == clave }

    private fun titulo(toma: Toma): String = listOfNotNull(toma.icono, toma.nombre).joinToString(" ")

    private fun textoDe(toma: Toma): String {
        val hora = toma.hora?.format(formatoHora).orEmpty()
        return if (toma.movida) "Movida de ayer · $hora" else hora
    }

    // ─────────────────────────── AlarmManager ───────────────────────────

    private fun programar(context: Context, codigo: Int, accion: String, momento: LocalDateTime) {
        programar(context, pendiente(context, codigo, accion), momento)
    }

    private fun programar(context: Context, intent: PendingIntent, momento: LocalDateTime) {
        val am = alarmas(context)
        val milis = aMilis(momento)
        try {
            if (puedeExactas(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, milis, intent)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, milis, intent)
            }
        } catch (e: SecurityException) {
            Log.w("Maibi", "Sin permiso de alarmas exactas; se usa una aproximada", e)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, milis, intent)
        }
    }

    private fun cancelar(context: Context, codigo: Int, accion: String) {
        alarmas(context).cancel(pendiente(context, codigo, accion))
    }

    private fun pendiente(context: Context, codigo: Int, accion: String): PendingIntent =
        PendingIntent.getBroadcast(
            context, codigo, Intent(context, AlarmaReceptor::class.java).setAction(accion),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    // ─────────────────────────── Auxiliares ───────────────────────────

    private fun alarmas(context: Context) = context.getSystemService(AlarmManager::class.java)

    private fun prefs(context: Context) = context.getSharedPreferences("alarmas", Context.MODE_PRIVATE)

    private fun guardarUltimoAviso(context: Context, momento: LocalDateTime) {
        prefs(context).edit().putLong(ULTIMO_AVISO, aMilis(momento)).apply()
    }

    private fun llave(clave: ClaveToma) = PREFIJO_POSPUESTO + aTexto(clave)

    private fun aTexto(c: ClaveToma) = "${c.habitoId},${c.horarioId},${c.programada},${c.efectiva}"

    private fun deTexto(texto: String): ClaveToma? = runCatching {
        val (h, hr, p, e) = texto.split(",")
        ClaveToma(h.toLong(), hr.toLong(), LocalDate.parse(p), LocalDate.parse(e))
    }.getOrNull()

    private fun aMilis(fecha: LocalDateTime): Long = fecha.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun aFecha(milis: Long): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(milis), ZoneId.systemDefault())
}
