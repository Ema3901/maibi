# Maibi: Rutinas con Fufu

Rutinas de cuidado personal, **100% offline**, para Android.

Maibi (毎美, *"belleza de cada día"*) te ayuda a llevar las rutinas que **no son diarias** y que es fácil perder de vista: vitaminas cada 2 días, mascarilla cada 3, ejercicio solo los fines de semana, el ciclo de lavado de cabello, cremas que caducan 12 meses después de abiertas... Todo con la compañía de **Fufu**, una chinchilla pixel art.

> Estado: **en desarrollo** (fase 1: núcleo). Todavía no hay versión descargable.

## Qué hace

- **Repeticiones flexibles**: cada N días, días de la semana, días del mes, primer o último día del mes, "primer lunes del mes", fechas específicas, ciclos rotativos, "X veces por semana", "cada 7 a 10 días" y "según necesidad".
- **Rutinas con pasos**: una sola notificación para la rutina de la mañana, con cada paso para ir tachando.
- **Notificaciones con acciones**: *Hecho*, *Recordar en la noche* u *Omitir* (con opción de mover solo esa vez para mañana).
- **Cierre del día**: un aviso con lo que quedó pendiente.
- **Rachas e historial** por hábito.
- **Recordatorios suaves**: bálsamo, perfume o bloqueador "de vez en cuando", sin saturar.
- **Productos y caducidad**: fecha de apertura, meses de duración, reservas, ubicación y lista de compras.
- **Fotos con el fondo quitado** por un modelo de IA que corre en el teléfono.
- **Fufu**: un mini agente local al que le puedes escribir ("¿qué me falta hoy?", "ya me tomé las vitaminas").
- **Respaldo** en un archivo para cambiar de teléfono sin perder nada.

## Privacidad

La app **no pide permiso de internet**. Nada sale de tu teléfono: sin cuentas, sin nube, sin analíticas.

## Tecnologías

| Parte | Tecnología |
|---|---|
| App | Kotlin, Jetpack Compose, Material 3 |
| Datos | Room (SQLite), DataStore |
| Recordatorios | AlarmManager, WorkManager |
| IA en el teléfono | TensorFlow Lite (LiteRT) |
| Entrenamiento | Python, scikit-learn, TensorFlow |

## Estructura

```
maibi/
├── app/            # Proyecto Android (Kotlin)
└── ml/             # Python: datasets, notebooks y entrenamiento de modelos
    ├── segmentacion/
    └── companero/
```

## Requisitos

Android 8.0 (API 26) o superior.

## Licencia

[MIT](LICENSE) © 2026 Emanuel Vazquez
