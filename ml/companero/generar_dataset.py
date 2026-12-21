"""
Genera el dataset de intenciones de Fufu a partir de plantillas.

No necesita librerías externas: solo Python 3.10 o más reciente.

    python ml/companero/generar_dataset.py

Salida (en ml/companero/datos/generado/):
    entrenamiento.csv, validacion.csv, prueba.csv  ->  columnas: texto, texto_enmascarado, intencion
    resumen.txt                                    ->  conteos por intención

La división se hace **por plantilla** (no por frase), para que validación y prueba
midan si el modelo entiende frases que no vio, y no solo variaciones de las que ya vio.
"""

from __future__ import annotations

import argparse
import csv
import json
import random
import re
import unicodedata
from collections import Counter, defaultdict
from pathlib import Path

RAIZ = Path(__file__).resolve().parent
DATOS = RAIZ / "datos"
SALIDA = DATOS / "generado"

MULETILLAS_INICIO = ["oye ", "oye fufu ", "fufu ", "oie ", "mira ", "una pregunta ", "porfa ", "ey "]
MULETILLAS_FIN = [" porfa", " por favor", " plis", " fufu", " jaja", " xfa", "?", "??", "!", " :)", " pls"]

# Teclas vecinas en un teclado QWERTY en español, para simular errores de dedo.
VECINAS = {
    "a": "qsz", "b": "vn", "c": "xv", "d": "sf", "e": "wr", "f": "dg", "g": "fh", "h": "gj", "i": "uo",
    "j": "hk", "k": "jl", "l": "kñ", "m": "n", "n": "bm", "o": "ip", "p": "o", "q": "wa", "r": "et",
    "s": "ad", "t": "ry", "u": "yi", "v": "cb", "w": "qe", "x": "zc", "y": "tu", "z": "x", "ñ": "l",
}

# Abreviaturas comunes en mensajes.
ABREVIATURAS = [
    (r"\bque\b", "q"), (r"\bpor que\b", "xq"), (r"\bpor favor\b", "xfa"), (r"\btambien\b", "tmb"),
    (r"\bde\b", "d"), (r"\bmañana\b", "mñn"), (r"\bpara\b", "pa"),
]


def quitar_acentos(texto: str) -> str:
    """Quita acentos pero conserva la ñ."""
    texto = texto.replace("ñ", "\0")
    sin = "".join(c for c in unicodedata.normalize("NFD", texto) if unicodedata.category(c) != "Mn")
    return sin.replace("\0", "ñ")


def normalizar(texto: str) -> str:
    """La misma normalización que hará la app antes de pasar el texto al modelo. Conserva las etiquetas <habito>."""
    texto = quitar_acentos(texto.lower())
    texto = re.sub(r"[^a-zñ0-9?!<> ]+", " ", texto)
    return re.sub(r"\s+", " ", texto).strip()


def error_de_dedo(texto: str, rng: random.Random) -> str:
    letras = [i for i, c in enumerate(texto) if c in VECINAS]
    if not letras:
        return texto
    i = rng.choice(letras)
    tipo = rng.random()
    if tipo < 0.4:  # cambiar por tecla vecina
        return texto[:i] + rng.choice(VECINAS[texto[i]]) + texto[i + 1:]
    if tipo < 0.7:  # letra repetida
        return texto[:i] + texto[i] + texto[i:]
    if tipo < 0.9 and len(texto) > 4:  # letra faltante
        return texto[:i] + texto[i + 1:]
    if i + 1 < len(texto):  # letras invertidas
        return texto[:i] + texto[i + 1] + texto[i] + texto[i + 2:]
    return texto


def alargar_vocal(texto: str, rng: random.Random) -> str:
    """'holaaa', 'graciaaas'."""
    vocales = [i for i, c in enumerate(texto) if c in "aeiou"]
    if not vocales:
        return texto
    i = rng.choice(vocales[-2:])
    return texto[:i] + texto[i] * rng.randint(2, 4) + texto[i + 1:]


def variar(texto: str, rng: random.Random) -> str:
    """Aplica 0 a 3 variaciones al azar."""
    if rng.random() < 0.25:
        texto = rng.choice(MULETILLAS_INICIO) + texto
    if rng.random() < 0.25:
        texto = texto + rng.choice(MULETILLAS_FIN)
    if rng.random() < 0.15:
        for patron, abrev in ABREVIATURAS:
            if re.search(patron, texto) and rng.random() < 0.5:
                texto = re.sub(patron, abrev, texto, count=1)
    if rng.random() < 0.2:
        texto = error_de_dedo(texto, rng)
    if rng.random() < 0.08:
        texto = alargar_vocal(texto, rng)
    if rng.random() < 0.1:
        texto = texto.upper()
    elif rng.random() < 0.2:
        texto = texto.capitalize()
    return texto


def rellenar(plantilla: str, entidades: dict[str, list[str]], rng: random.Random) -> str:
    def reemplazo(m: re.Match) -> str:
        return rng.choice(entidades[m.group(1)])

    return re.sub(r"\{([A-Z]+)\}", reemplazo, plantilla)


# Marcadores temporales: no tienen letras, así que las variaciones no los tocan.
MARCAS = {"HABITO": "§1§", "PRODUCTO": "§2§", "HORA": "§3§", "DIA": "§4§"}

# Hábitos y productos comparten etiqueta: en la app, "el bloqueador" puede ser las dos cosas.
ETIQUETAS = {"HABITO": "<cosa>", "PRODUCTO": "<cosa>", "HORA": "<hora>", "DIA": "<dia>"}


def cargar_entidades() -> list[tuple[str, str]]:
    """(texto normalizado, etiqueta), del más largo al más corto, para reemplazar primero 'la crema de noche'."""
    entidades = json.loads((DATOS / "entidades.json").read_text(encoding="utf-8"))
    entidades.pop("_comentario", None)
    pares = {(normalizar(v), ETIQUETAS[t]) for t, valores in entidades.items() for v in valores}
    return sorted(pares, key=lambda p: (-len(p[0]), p[0]))


def enmascarar(texto: str, entidades: list[tuple[str, str]]) -> str:
    """
    Reemplaza hábitos, productos, horas y días por etiquetas (<cosa>, <hora>, <dia>).

    Es lo mismo que hará la app antes de llamar al modelo (con los hábitos y productos que registró
    el usuario). Así el clasificador aprende la **forma** de la frase y no se confunde con nombres
    que aparecen en todas las intenciones.
    """
    t = f" {normalizar(texto)} "
    for valor, etiqueta in entidades:
        t = re.sub(rf"(?<= ){re.escape(valor)}(?= )", etiqueta, t)
    return re.sub(r"\s+", " ", t).strip()


def frase(plantilla: str, entidades: dict[str, list[str]], rng: random.Random, con_variacion: bool) -> str:
    """Rellena la plantilla. Las variaciones se aplican antes de rellenar para no deformar las entidades."""
    base = plantilla
    for tipo, marca in MARCAS.items():
        base = base.replace("{" + tipo + "}", marca)
    if con_variacion:
        base = variar(base, rng)
    for tipo, marca in MARCAS.items():
        while marca in base:
            base = base.replace(marca, rng.choice(entidades[tipo]), 1)
    return base


def generar(por_plantilla: int, semilla: int) -> dict[str, list[tuple[str, str, str]]]:
    rng = random.Random(semilla)
    intenciones = json.loads((DATOS / "intenciones.json").read_text(encoding="utf-8"))
    entidades = json.loads((DATOS / "entidades.json").read_text(encoding="utf-8"))
    intenciones.pop("_comentario", None)
    entidades.pop("_comentario", None)
    lista_entidades = cargar_entidades()

    divisiones: dict[str, list[tuple[str, str, str]]] = {"entrenamiento": [], "validacion": [], "prueba": []}
    vistas: set[str] = set()

    for intencion, datos in intenciones.items():
        plantillas = list(dict.fromkeys(datos["ejemplos"]))
        rng.shuffle(plantillas)
        n = len(plantillas)
        n_prueba = max(1, round(n * 0.15))
        n_val = max(1, round(n * 0.15))
        grupos = {
            "prueba": plantillas[:n_prueba],
            "validacion": plantillas[n_prueba:n_prueba + n_val],
            "entrenamiento": plantillas[n_prueba + n_val:],
        }
        for division, lista in grupos.items():
            for plantilla in lista:
                intentos = por_plantilla * (3 if "{" in plantilla else 1)
                frases = {frase(plantilla, entidades, rng, con_variacion=False)}
                for _ in range(intentos * 3):
                    if len(frases) >= intentos:
                        break
                    frases.add(frase(plantilla, entidades, rng, con_variacion=True))
                for texto in frases:
                    clave = normalizar(texto)
                    if not clave or clave in vistas:
                        continue
                    vistas.add(clave)
                    divisiones[division].append((texto, enmascarar(texto, lista_entidades), intencion))

    for filas in divisiones.values():
        rng.shuffle(filas)
    return divisiones


def guardar(divisiones: dict[str, list[tuple[str, str, str]]]) -> None:
    SALIDA.mkdir(parents=True, exist_ok=True)
    resumen = []
    for division, filas in divisiones.items():
        with (SALIDA / f"{division}.csv").open("w", encoding="utf-8", newline="") as f:
            escritor = csv.writer(f)
            escritor.writerow(["texto", "texto_enmascarado", "intencion"])
            escritor.writerows(filas)
        conteo = Counter(i for _, _, i in filas)
        resumen.append(f"== {division}: {len(filas)} frases ==")
        resumen += [f"  {i:<22}{c:>5}" for i, c in sorted(conteo.items())]
        resumen.append("")
    texto = "\n".join(resumen)
    (SALIDA / "resumen.txt").write_text(texto, encoding="utf-8")
    print(texto)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--por-plantilla", type=int, default=8, help="Variaciones por plantilla (por defecto 8)")
    parser.add_argument("--semilla", type=int, default=3901, help="Semilla para que el resultado sea reproducible")
    args = parser.parse_args()
    guardar(generar(args.por_plantilla, args.semilla))


if __name__ == "__main__":
    main()
