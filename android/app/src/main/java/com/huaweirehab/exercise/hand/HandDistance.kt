package com.huaweirehab.exercise.hand

import com.huaweirehab.core.model.HandKeypoint
import kotlin.math.hypot

// Port fiel de Detector_MANOS.distance() en deteccion.py.
//
// OJO: esto NO es la distancia euclidiana real entre p1 y p2 — es
// exactamente 1/4 de esa distancia. Verificación algebraica (ya
// documentada en el plan de migración §1):
//   cx = (x1+x2)/2 ; Trcx = (cx+x1)/2  =>  x1 - Trcx = (x1-x2)/4
// (mismo razonamiento para y). Los umbrales NIVEL=10 (DIFÍCIL) y NIVEL=20
// (FÁCIL) del proyecto original están calibrados contra esta métrica
// cuarto-escalada, así que se replica la fórmula tal cual — usar distancia
// real aquí rompería silenciosamente esos umbrales.
fun quarterDistance(p1: HandKeypoint, p2: HandKeypoint): Float {
    val cx = (p1.x + p2.x) / 2f
    val cy = (p1.y + p2.y) / 2f
    val trcx = (cx + p1.x) / 2f
    val trcy = (cy + p1.y) / 2f
    // kotlin.math.hypot solo tiene overload para Double.
    return hypot((p1.x - trcx).toDouble(), (p1.y - trcy).toDouble()).toFloat()
}
