"""
Línea base rápida, en Python puro (sin librerías): Naive Bayes con n-gramas de caracteres.

Sirve para comprobar que el dataset se puede aprender antes de entrenar el modelo real
(scikit-learn y luego TensorFlow Lite) en la PC personal.

    python ml/companero/generar_dataset.py
    python ml/companero/linea_base.py
"""

from __future__ import annotations

import csv
import math
from collections import Counter, defaultdict

from generar_dataset import SALIDA, cargar_entidades, normalizar
from generar_dataset import enmascarar as _enmascarar

ENTIDADES = cargar_entidades()


def enmascarar(texto: str) -> str:
    return _enmascarar(texto, ENTIDADES)


def ngramas(texto: str, minimo: int = 2, maximo: int = 4) -> list[str]:
    t = f" {normalizar(texto)} "
    caracteres = [t[i:i + n] for n in range(minimo, maximo + 1) for i in range(len(t) - n + 1)]
    palabras = t.split()
    return caracteres + [f"w:{p}" for p in palabras] + [f"b:{a}_{b}" for a, b in zip(palabras, palabras[1:])]


def leer(nombre: str) -> list[tuple[str, str]]:
    with (SALIDA / f"{nombre}.csv").open(encoding="utf-8") as f:
        return [(fila["texto_enmascarado"], fila["intencion"]) for fila in csv.DictReader(f)]


class NaiveBayes:
    def __init__(self, alfa: float = 0.5):
        self.alfa = alfa

    def entrenar(self, filas: list[tuple[str, str]]) -> "NaiveBayes":
        self.conteos: dict[str, Counter] = defaultdict(Counter)
        self.previas = Counter(i for _, i in filas)
        for texto, intencion in filas:
            self.conteos[intencion].update(ngramas(texto))
        self.vocabulario = {g for c in self.conteos.values() for g in c}
        self.totales = {i: sum(c.values()) for i, c in self.conteos.items()}
        return self

    def puntajes(self, texto: str) -> dict[str, float]:
        v = len(self.vocabulario)
        n = sum(self.previas.values())
        gramas = ngramas(texto)
        return {
            i: math.log(self.previas[i] / n)
            + sum(math.log((self.conteos[i][g] + self.alfa) / (self.totales[i] + self.alfa * v)) for g in gramas)
            for i in self.conteos
        }

    def predecir(self, texto: str) -> str:
        p = self.puntajes(texto)
        return max(p, key=p.get)


def evaluar(modelo: NaiveBayes, filas: list[tuple[str, str]], titulo: str) -> None:
    aciertos = Counter()
    totales = Counter()
    confusiones = Counter()
    for texto, real in filas:
        pred = modelo.predecir(texto)
        totales[real] += 1
        if pred == real:
            aciertos[real] += 1
        else:
            confusiones[(real, pred)] += 1
    total = sum(totales.values())
    print(f"\n== {titulo}: exactitud {sum(aciertos.values()) / total:.1%} ({total} frases) ==")
    for i in sorted(totales):
        print(f"  {i:<22}{aciertos[i] / totales[i]:>7.1%}")
    if confusiones:
        print("  Confusiones más comunes (real -> predicha):")
        for (real, pred), c in confusiones.most_common(6):
            print(f"    {real} -> {pred}: {c}")


def main() -> None:
    modelo = NaiveBayes().entrenar(leer("entrenamiento"))
    evaluar(modelo, leer("validacion"), "validación")
    evaluar(modelo, leer("prueba"), "prueba")

    print("\n== Frases a mano ==")
    for frase in ["Buenos días Fufu!!", "ya me puse el bloqueador", "q me falta hoy", "cuanto llevo con las vitaminas",
                  "se me acabo el shampoo", "recuerdamelo en la noche", "cuantas pastillas de valeriana me tomo",
                  "quien ganó el mundial", "hoy no puedo, mejor mañana", "estoy bien cansada"]:
        print(f"  {frase:<42} -> {modelo.predecir(enmascarar(frase)):<20} ({enmascarar(frase)})")


if __name__ == "__main__":
    main()
