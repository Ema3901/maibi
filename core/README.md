# core

La lógica de Maibi en **Kotlin puro**, sin dependencias de Android. Decide qué toca hoy, cuándo toca la siguiente vez, cómo van las rachas y cuándo caduca un producto.

Al no depender de Android, sus pruebas corren en segundos en la computadora, sin emulador.

## Paquetes

| Paquete | Qué hace |
|---|---|
| `regla` | Tipos de repetición (`Regla`), fechas de calendario (`Calendario`) y reglas flexibles (`Flexible`): "X veces por semana" y "cada 7 a 10 días". |
| `agenda` | Ocurrencias reales de un hábito: "mover para mañana" (solo esa vez) y pausas. |
| `tiempo` | El día lógico: lo que se marca a la 1:00 a. m. cuenta para el día anterior. |
| `recordatorio` | Qué botón de posponer mostrar ("en la noche" o "en 1 hora") y cuándo vuelve a sonar. |
| `rutina` | Avance de rutinas con pasos obligatorios y opcionales. |
| `racha` | Rachas, mejor racha y porcentaje de cumplimiento. |
| `caducidad` | Fecha límite de un producto (apertura + meses o fecha impresa) y avisos. |
| `suave` | Reparte los recordatorios "de vez en cuando" sin saturar: tope diario, separación y agrupación. |

## Pruebas

Desde la raíz del proyecto:

```powershell
.\gradlew :core:test
```

O en Android Studio: clic derecho en `core/src/test` > **Run 'Tests in core'**.
