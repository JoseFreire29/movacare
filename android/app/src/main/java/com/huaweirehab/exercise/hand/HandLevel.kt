package com.huaweirehab.exercise.hand

// Solo los 2 niveles reales expuestos en la UI actual (interfaz.py): NIVEL=10
// (DIFÍCIL, umbral más estricto) y NIVEL=20 (FÁCIL, más permisivo). El nivel
// "MEDIO" (NIVEL=15) existe como rama funcional en guardar_datos.py pero
// interfaz.py nunca lo expone al usuario — decisión ya confirmada de no
// portarlo, para no replicar código muerto.
enum class HandLevel(val nivel: Int) {
    DIFICIL(10),
    FACIL(20),
}
