package com.huaweirehab.exercise.hand

// Port fiel del patrón up/down/count que guardar_datos.py repite 5 veces
// (cont_ejercicio1_1..4 para el Ejercicio 1, cont2 para el Ejercicio 2):
// cuenta una repetición cada vez que `active` pasa de false -> true -> false
// (toca y suelta). Una sola clase reusada en vez de duplicar el método 5
// veces como en el Python original.
class FingerEdgeCounter {
    private var up = false
    private var down = false
    private var count = 0

    fun update(active: Boolean): Int {
        if (!active) up = true
        if (up && !down && active) down = true
        if (up && down && !active) {
            count += 1
            up = false
            down = false
        }
        return count
    }
}
