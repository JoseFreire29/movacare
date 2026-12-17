package com.huaweirehab.core.camera

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.huaweirehab.core.model.DetectedBody
import com.huaweirehab.core.model.DetectedHand

// Mapea coordenadas del bitmap analizado (srcWidth x srcHeight) al espacio de
// la vista del preview. PreviewView usa ScaleType.FILL_CENTER (escala uniforme
// + recorte centrado), así que se replica esa misma transformación. `mirror`
// para cámara frontal: PreviewView espeja el preview, el bitmap analizado no.
class ImageToViewMapper(
    private val srcWidth: Int,
    private val srcHeight: Int,
    viewWidth: Float,
    viewHeight: Float,
    private val mirror: Boolean,
) {
    private val scale = maxOf(viewWidth / srcWidth, viewHeight / srcHeight)
    private val offsetX = (viewWidth - srcWidth * scale) / 2f
    private val offsetY = (viewHeight - srcHeight * scale) / 2f

    fun map(x: Float, y: Float): Offset {
        val srcX = if (mirror) srcWidth - x else x
        return Offset(srcX * scale + offsetX, y * scale + offsetY)
    }
}

// Conexiones entre los 21 puntos: cada dedo como cadena completa
// (muñeca -> base -> nudillos -> punta) más el arco de la palma. Es el mismo
// conjunto que mp.solutions.hands.HAND_CONNECTIONS, que dibujaba
// deteccion.py:find_hands en el proyecto Python.
private val HAND_CONNECTIONS = listOf(
    0 to 1, 1 to 2, 2 to 3, 3 to 4, // pulgar
    0 to 5, 5 to 6, 6 to 7, 7 to 8, // índice
    9 to 10, 10 to 11, 11 to 12, // medio
    13 to 14, 14 to 15, 15 to 16, // anular
    0 to 17, 17 to 18, 18 to 19, 19 to 20, // meñique
    5 to 9, 9 to 13, 13 to 17, // palma
)

private val PointColor = Color(0xFF00E5FF)
private val BoneColor = Color(0xCC00E5FF)

fun DrawScope.drawHands(hands: List<DetectedHand>, mapper: ImageToViewMapper) {
    hands.forEach { hand ->
        HAND_CONNECTIONS.forEach { (from, to) ->
            val a = hand.keypoint(from) ?: return@forEach
            val b = hand.keypoint(to) ?: return@forEach
            drawLine(
                color = BoneColor,
                start = mapper.map(a.x, a.y),
                end = mapper.map(b.x, b.y),
                strokeWidth = 4f,
            )
        }
        hand.keypoints.forEach { keypoint ->
            drawCircle(
                color = PointColor,
                radius = 7f,
                center = mapper.map(keypoint.x, keypoint.y),
            )
        }
    }
}

// Esqueleto del cuerpo (Skeleton Detection): hombros, brazos, tronco y
// piernas. Las articulaciones de `highlight` (el brazo que se evalúa) se
// dibujan más gruesas y en otro color para que el paciente vea qué se mide.
private val BODY_CONNECTIONS = listOf(
    DetectedBody.HEAD_TOP to DetectedBody.NECK,
    DetectedBody.NECK to DetectedBody.RIGHT_SHOULDER,
    DetectedBody.NECK to DetectedBody.LEFT_SHOULDER,
    DetectedBody.RIGHT_SHOULDER to DetectedBody.RIGHT_ELBOW,
    DetectedBody.RIGHT_ELBOW to DetectedBody.RIGHT_WRIST,
    DetectedBody.LEFT_SHOULDER to DetectedBody.LEFT_ELBOW,
    DetectedBody.LEFT_ELBOW to DetectedBody.LEFT_WRIST,
    DetectedBody.RIGHT_SHOULDER to DetectedBody.RIGHT_HIP,
    DetectedBody.LEFT_SHOULDER to DetectedBody.LEFT_HIP,
    DetectedBody.RIGHT_HIP to DetectedBody.LEFT_HIP,
    DetectedBody.RIGHT_HIP to DetectedBody.RIGHT_KNEE,
    DetectedBody.RIGHT_KNEE to DetectedBody.RIGHT_ANKLE,
    DetectedBody.LEFT_HIP to DetectedBody.LEFT_KNEE,
    DetectedBody.LEFT_KNEE to DetectedBody.LEFT_ANKLE,
)

private val HighlightColor = Color(0xFF4ADE80)

fun DrawScope.drawBodies(bodies: List<DetectedBody>, mapper: ImageToViewMapper, highlight: Set<Int> = emptySet()) {
    bodies.forEach { body ->
        BODY_CONNECTIONS.forEach { (from, to) ->
            val a = body.joint(from) ?: return@forEach
            val b = body.joint(to) ?: return@forEach
            val hot = from in highlight && to in highlight
            drawLine(
                color = if (hot) HighlightColor else BoneColor,
                start = mapper.map(a.x, a.y),
                end = mapper.map(b.x, b.y),
                strokeWidth = if (hot) 10f else 5f,
            )
        }
        body.joints.filter { it.isValid }.forEach { joint ->
            val hot = joint.type in highlight
            drawCircle(
                color = if (hot) HighlightColor else PointColor,
                radius = if (hot) 12f else 8f,
                center = mapper.map(joint.x, joint.y),
            )
        }
    }
}
