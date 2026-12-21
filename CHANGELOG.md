# Cambios

Todos los cambios importantes de Maibi se anotan aquí.
Formato basado en [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/); versiones con [SemVer](https://semver.org/lang/es/).

## [Sin publicar]

### Agregado
- Módulo `core` (Kotlin puro) con pruebas:
  - Reglas de repetición: cada N días, días de la semana, días del mes, último día del mes, N-ésimo día de la semana del mes, fechas cada año y ciclos.
  - Reglas flexibles: "X veces por semana" y "cada X a Y días".
  - Agenda: "mover para mañana" (solo esa vez) y pausas.
  - Día lógico configurable (lo marcado de madrugada cuenta para el día anterior).
  - Posponer: "en la noche" o "en 1 hora".
  - Rutinas con pasos obligatorios y opcionales.
  - Rachas, mejor racha y porcentaje.
  - Caducidad de productos.
  - Reparto de recordatorios suaves con tope diario, separación y agrupación.
- Dataset de intenciones de Fufu (16 intenciones), generador con variaciones y línea base en Python puro.
- README, licencia MIT, `.gitignore` y `.gitattributes`.
