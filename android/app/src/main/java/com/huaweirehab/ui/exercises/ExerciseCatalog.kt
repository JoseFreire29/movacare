package com.huaweirehab.ui.exercises

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.ui.graphics.vector.ImageVector
import com.huaweirehab.exercise.ExerciseType

// Textos e íconos de cada ejercicio, en un solo lugar para que inicio,
// ejercicios, progreso, sesión en vivo y resultados digan lo mismo.
data class ExerciseInfo(
    val type: ExerciseType,
    val icon: ImageVector,
    val area: String,
    val focus: String,
    val summary: String,
    val description: String,
    val steps: List<String>,
    val tip: String,
    val easyText: String,
    val hardText: String,
    val duration: String,
    // Ejercicios por rango de movimiento: qué se mide y cómo se llama en pantalla.
    val angleName: String = "",
    val restHint: String = "",
    val moveHint: String = "",
    val returnHint: String = "",
    val startHint: String = "",
    val lostHint: String = "",
    val countdownText: String = "",
) {
    val name: String get() = type.displayName
}

val ExerciseType.info: ExerciseInfo
    get() = when (this) {
        ExerciseType.THUMB_OPPOSITION -> ExerciseInfo(
            type = this,
            icon = Icons.Rounded.PanTool,
            area = "Mano",
            focus = "Motricidad fina",
            summary = "Con el pulgar toca el índice, el medio, el anular y el meñique, en orden.",
            description = "Mejora la coordinación y la movilidad de los dedos llevando la punta del " +
                "pulgar a la punta de cada dedo, en orden: índice, medio, anular y meñique.",
            steps = listOf(
                "Coloca la mano abierta frente a la cámara, con la palma hacia ella.",
                "Con la punta del pulgar toca y suelta, en este orden: índice → medio → anular → meñique.",
                "Al soltar el meñique se cuenta una repetición. Si tocas un dedo fuera de orden no avanza: toca el que sigue.",
            ),
            tip = "Busca buena iluminación y mantén toda la mano dentro de la imagen.",
            easyText = "Cuenta el toque aunque los dedos queden un poco separados. Ideal para empezar.",
            hardText = "Exige un contacto más preciso entre la yema del pulgar y la de cada dedo.",
            duration = "≈ 2 min",
            countdownText = "Coloca tu mano frente a la cámara",
        )

        ExerciseType.ELBOW_FLEXION -> ExerciseInfo(
            type = this,
            icon = Icons.Rounded.FitnessCenter,
            area = "Brazo",
            focus = "Movilidad de codo",
            summary = "De perfil a la cámara, dobla el codo llevando el puño hacia el hombro y vuelve a estirar el brazo.",
            description = "Recupera el rango de movimiento del codo: estira el brazo por completo y " +
                "flexiónalo llevando el puño hacia el hombro, con el brazo pegado al cuerpo.",
            steps = listOf(
                "Aléjate 1,5–2 m y ponte de perfil a la cámara: deben verse tu hombro, tu codo y tu muñeca.",
                "Empieza con el brazo estirado hacia abajo y el puño cerrado.",
                "Dobla el codo llevando el puño hacia el hombro, sin mover el brazo de arriba.",
                "Vuelve a estirar el brazo por completo: ahí se cuenta la repetición.",
            ),
            tip = "Mantén el codo pegado al costado y haz el movimiento despacio y controlado.",
            easyText = "Cuenta la repetición cuando el codo se dobla al menos 80°.",
            hardText = "Exige doblar el codo al menos 110° y estirarlo casi por completo.",
            duration = "≈ 2 min",
            angleName = "Flexión del codo",
            restHint = "Dobla el codo: lleva el puño hacia el hombro",
            moveHint = "Sigue doblando el codo",
            returnHint = "¡Bien! Ahora estira el brazo",
            startHint = "Estira el brazo hacia abajo para empezar",
            lostHint = "No vemos tu brazo. Ponte de perfil y aléjate hasta que se vean tu hombro, tu codo y tu muñeca.",
            countdownText = "Ponte de perfil, con el brazo estirado",
        )

        ExerciseType.WRIST_DEVIATION -> ExerciseInfo(
            type = this,
            icon = Icons.Rounded.WavingHand,
            area = "Muñeca",
            focus = "Movilidad de muñeca",
            summary = "Con la palma hacia la cámara, inclina la mano hacia un lado y vuelve al centro.",
            description = "Trabaja la desviación lateral de la muñeca: con el antebrazo quieto y la palma " +
                "hacia la cámara, inclina la mano hacia un costado (radial o cubital) y regresa al centro.",
            steps = listOf(
                "Apoya el codo y deja el antebrazo vertical, con la palma abierta hacia la cámara.",
                "Sin mover el antebrazo, inclina la mano hacia un lado como un limpiaparabrisas.",
                "Vuelve a poner la mano recta: ahí se cuenta la repetición.",
            ),
            tip = "Solo se mueve la muñeca: el antebrazo se queda quieto y vertical.",
            easyText = "Cuenta la repetición desde 25° de inclinación.",
            hardText = "Exige inclinar la mano al menos 40° y volver bien al centro.",
            duration = "≈ 2 min",
            angleName = "Inclinación de la muñeca",
            restHint = "Inclina la mano hacia un lado",
            moveHint = "Un poco más de inclinación",
            returnHint = "¡Bien! Vuelve la mano al centro",
            startHint = "Pon la mano recta, con los dedos hacia arriba",
            lostHint = "No vemos tu mano. Colócala frente a la cámara, con la palma hacia ella.",
            countdownText = "Palma hacia la cámara, dedos hacia arriba",
        )
    }
