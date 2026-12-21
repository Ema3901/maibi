# Fufu: clasificador de intenciones

Fufu entiende lo que le escribes en tres pasos:

1. **Normaliza** el texto: minúsculas y sin acentos.
2. **Enmascara** los hábitos, productos, horas y días que encuentra: `"ya me puse el bloqueador"` se convierte en `"ya me puse <cosa>"`. La app usa los nombres que registró el usuario. Así el modelo aprende la **forma** de la frase y no se confunde con nombres que aparecen en todas las intenciones.
3. **Clasifica** la intención con un modelo pequeño que corre en el teléfono (TensorFlow Lite).

Después, la app consulta sus datos reales y responde con las plantillas de `datos/respuestas.json`. **Fufu nunca inventa datos.**

## Intenciones

| Intención | Ejemplo |
|---|---|
| `saludo` | "buenos días fufu" |
| `despedida` | "ya me voy a dormir" |
| `como_estas` | "¿cómo estás?", "¿por qué no te mojas?" |
| `agradecer` | "gracias fufu" |
| `estado_animo` | "estoy cansado" |
| `que_falta_hoy` | "¿qué me falta hoy?" |
| `cuando_toca` | "¿cuándo me toca la mascarilla?" |
| `marcar_hecho` | "ya me tomé las vitaminas" |
| `posponer` | "recuérdamelo en la noche" |
| `omitir` | "hoy no, mejor mañana" |
| `consultar_racha` | "¿cuántos días llevo?" |
| `consultar_caducidad` | "¿qué está por caducar?" |
| `se_acabo` | "se me acabó el shampoo" |
| `ayuda` | "¿qué puedes hacer?" |
| `medico` | "¿cuántas pastillas me tomo?" → Fufu no responde dosis |
| `fuera_de_tema` | "¿quién ganó el partido?" |

## Archivos

| Archivo | Qué es |
|---|---|
| `datos/intenciones.json` | Plantillas de frases por intención. **Aquí se agregan ejemplos nuevos.** |
| `datos/entidades.json` | Hábitos, productos, horas y días de ejemplo para rellenar las plantillas. |
| `datos/respuestas.json` | Personalidad y respuestas de Fufu. |
| `generar_dataset.py` | Genera el dataset con variaciones: errores de dedo, sin acentos, muletillas, abreviaturas. |
| `linea_base.py` | Línea base en Python puro (Naive Bayes) para comprobar que el dataset se puede aprender. |

## Uso

No necesita librerías:

```powershell
python ml/companero/generar_dataset.py
python ml/companero/linea_base.py
```

`generar_dataset.py` crea `datos/generado/{entrenamiento,validacion,prueba}.csv`, con las columnas `texto`, `texto_enmascarado` e `intencion`. Estos archivos no se suben al repo; se regeneran con la misma semilla.

## Cómo se evalúa

La división en entrenamiento, validación y prueba se hace **por plantilla, no por frase**. Validación y prueba solo tienen frases de plantillas que el modelo nunca vio. Así se mide si entiende frases nuevas, y no si solo memorizó variaciones. Es una prueba difícil a propósito.

## Resultados

| Modelo | Validación | Prueba | Notas |
|---|---|---|---|
| Naive Bayes, n-gramas de caracteres y palabras (`linea_base.py`) | 70% | 68% | Línea base para superar. |
| TF-IDF + regresión logística (scikit-learn) | — | — | Siguiente paso. |
| Red pequeña (Keras) → TFLite cuantizado | — | — | Modelo final para la app. |

Para mejorar los resultados, la forma más directa es **agregar plantillas** en `intenciones.json`, sobre todo en las intenciones más confundidas (ver la salida de `linea_base.py`).
