# HuaweiRehab — Android (en construcción)

Este módulo es la app Android de MovaCare. Empezó como una migración del prototipo anterior en Python/MediaPipe (que no se incluye en este repositorio) y se construyó por fases.

## Estado actual: diseño moderno + dashboard de resultados (ver sección abajo)

- **Fase 0** (scaffold + AGConnect): completa y verificada.
- **Fase 1** (cámara CameraX): completa y verificada.
- **Fase 2** (Hand Keypoint Detection): completa y verificada en dispositivo real (Huawei MatePad SE 11). **Nota de infraestructura importante**: los emuladores estándar (x86_64) NO pueden correr las librerías nativas de Huawei ML Kit (son solo ARM), y Windows no puede emular ARM. A partir de aquí, todo lo que use Hand/Skeleton Detection se prueba en un dispositivo Huawei real por USB (o Cloud Debugging de AGC si no hay dispositivo a mano).
- **Fase 3** (overlay de keypoints): completa y verificada — incluyó una corrección de rotación de imagen (`HandKeypointAnalyzer.rotateIfNeeded`) sin la cual los puntos quedaban desalineados.
- **Fase 4** (esta fase): `exercise/hand/` — port fiel de `guardar_datos.Almacenar.contador(opcion=2)`:
  - `HandDistance.kt`: la métrica "cuarto de distancia" exacta de `deteccion.py:distance()` (no es distancia euclidiana real, es 1/4 — ver comentario en el archivo).
  - `FingerEdgeCounter.kt`: el patrón toca/suelta reusable (Python lo duplicaba 5 veces: `cont_ejercicio1_1..4` + `cont2`).
  - `HandLevel.kt`: solo FÁCIL (NIVEL=20) y DIFÍCIL (NIVEL=10) — el nivel MEDIO no se porta (decisión ya tomada).
  - ~~`SimultaneousOppositionExercise.kt`~~ (Ejercicio 2, solo pulgar↔meñique): **reemplazado** por la oposición secuencial — ver la sección "Oposición secuencial" abajo.
  - `ui/hand/HandExerciseScreen.kt`: conecta cámara + overlay + el ejercicio, con selector FÁCIL/DIFÍCIL y contador de reps en pantalla (se pone verde cuando el meñique está tocando el pulgar).

**Corrección post-verificación (conteo de repeticiones)**: el usuario reportó que a veces contaba una repetición sin tocar el meñique, o al tocar anular/medio. Verifiqué contra el código fuente real de Huawei ML Kit (extraído de la caché de Gradle en esta máquina con `javap`, no una suposición) que la numeración de los 21 puntos coincide con la que usamos (`TYPE_LITTLE_FINGER_FOURTH = 20` = punta del meñique), así que no era un problema de índices. El problema real: la detección de "toque" solo comparaba contra el umbral NIVEL, sin (a) exigir que el meñique fuera el dedo más cercano al pulgar, ni (b) filtrar ruido de un solo frame. `SimultaneousOppositionExercise.kt` ahora exige ambas cosas — ver el comentario en el archivo para el detalle.

## Rediseño de la app + dashboard de resultados

- **Se eliminaron los ejercicios de muñeca** (Fases 7-8: `exercise/wrist/`, `ui/wrist/`, `ui/guide/`, `res/raw/video_*.mp4`, Skeleton Detection y su prueba). La app vuelve a tener solo el ejercicio de mano (oposición secuencial del pulgar). El overlay completo de la mano (`HAND_CONNECTIONS`) se mantiene.
- **Navegación con menú lateral** (`ui/AppRoot.kt`, `NavigationRail`): Inicio, Ejercicios y Progreso. El ejercicio en vivo y el dashboard se abren a pantalla completa. Todo sigue en horizontal.
- **Tema** (`ui/theme/Theme.kt`): paleta roja de marca + neutros, modo claro y oscuro, colores de estado (`RehabTheme.colors`). Componentes compartidos en `ui/components/` (tarjetas, KPIs, anillo de progreso, gráficos con Canvas, formato en español).
- **Pantallas**: `ui/home/` (saludo, tarjeta para empezar, actividad semanal, estadísticas, última sesión), `ui/exercises/` (instrucciones + nivel + repeticiones objetivo), `ui/hand/HandExerciseScreen.kt` (cuenta regresiva, anillo de progreso, temporizador, fila con los 4 dedos de la secuencia, aviso de toque fuera de orden, barra de cercanía al dedo que toca, avisos si no se ve la mano, reiniciar/terminar; termina solo al llegar al objetivo), `ui/results/` (dashboard), `ui/history/` (progreso entre sesiones).
- **Datos por repetición**: `exercise/hand/HandSessionRecorder.kt` guarda qué dedo se toca en cada frame (en orden / fuera de orden / mano no visible) y, por repetición, el tiempo total y el tiempo de cada dedo. `HandSessionResult` calcula ritmo, regularidad (1 - coeficiente de variación), precisión del orden, tiempo promedio por dedo, visibilidad de la mano y una puntuación 0-100 (50 % objetivo, 20 % orden correcto, 20 % regularidad, 10 % mano visible).
- **Dashboard** (`ui/results/SessionResultsScreen.kt`): puntuación y comparación con la sesión anterior del mismo ejercicio, 6 KPIs (incluye "Orden correcto"), línea de tiempo de los 4 dedos (cada toque en su carril, verde en orden / ámbar fuera de orden, cada repetición marcada), barras del tiempo de cada repetición y del tiempo promedio por dedo, y un análisis automático en texto (más rápida/lenta, fatiga, toques fuera de orden, el dedo que más cuesta, visibilidad). Los gráficos se tocan/arrastran en horizontal para ver el valor exacto.
- **Historial local**: `session/SessionRepository.kt` guarda un resumen de cada sesión en `sessions.json` (almacenamiento privado de la app, sin dependencias nuevas).
- `HandKeypointSource` ya no tumba la app si el modelo nativo no carga (p.ej. emulador x86): marca la detección como no disponible.
- Nueva dependencia: `material-icons-extended` (versión del BOM de Compose). Se quitó `ml-computer-vision-skeleton`.
- Pruebas: `app/src/test/.../SequentialOppositionTest.kt` (11 pruebas: solo cuenta con los 4 dedos en orden, tocar solo el meñique nunca cuenta, saltarse un dedo no cuenta, ruido de un frame, rebote vs. retoque tardío, tiempos por dedo y por repetición, errores y mano perdida bajan la puntuación, sesión vacía, regularidad, racha de días).

## Oposición secuencial (corrección del ejercicio)

Una repetición ya NO es tocar pulgar↔meñique: el pulgar debe tocar y soltar, **en orden**, índice → medio → anular → meñique, y la repetición se suma al soltar el meñique. Es el "Ejercicio 1" del Python (`guardar_datos.Almacenar.contador(opcion=1)`), portado en `exercise/hand/SequentialOppositionExercise.kt`:
- Cada dedo se completa con el patrón toca/suelta de `FingerEdgeCounter` (`cont_ejercicio1_1..4`).
- Igual que en el Python, solo se escucha al dedo que toca: un dedo fuera de orden no avanza ni reinicia la secuencia (se retoma desde el dedo que tocaba). Esos toques se cuentan como "fuera de orden" para el feedback y la puntuación.
- Endurecimientos (los mismos de antes): el dedo que toca es el más cercano al pulgar y bajo NIVEL, con debounce de 2 lecturas. Se perdona volver a tocar el dedo recién soltado solo durante 3 lecturas (rebote del detector).

Compilar desde terminal: Gradle 8.7 no soporta el JDK 25 que trae Android Studio; usar el JDK 21 (`~/.jdks/jbr-21.0.11`) como `JAVA_HOME`.

Lo que NO existe todavía: validación formal del conteo contra secuencias grabadas (Fase 5), Mano Ejercicio 1 (Fase 6), Huawei Cloud, login.

## Pasos manuales pendientes (solo tú puedes hacerlos — requieren tu cuenta Huawei)

1. ~~Crear un proyecto en AppGallery Connect con `applicationId = com.huaweirehab.app`.~~ **Hecho.**
2. ~~Descargar el `agconnect-services.json` real y colocarlo en `android/app/agconnect-services.json`.~~ **Hecho** (verificado: `package_name` coincide con `com.huaweirehab.app`; el archivo está en `.gitignore`, no se sube al repo).
3. ~~Descomentar el plugin `com.huawei.agconnect` en ambos `build.gradle.kts`.~~ **Hecho.**
4. **Pendiente — habilitar HMS ML Kit** (Hand Keypoint Detection y Skeleton Detection) para este proyecto en la consola de AGC: entra al proyecto en AGC → "Build" (o "Construir") → "ML Kit" → activa esas dos APIs. No es bloqueante para compilar la Fase 0, pero **sí es obligatorio antes de la Fase 2** (Hand Keypoint Detection).
5. **Pendiente — abrir la carpeta `android/` en Android Studio** (recomendado Hedgehog/Iguana o más reciente):
   - Al abrir, Android Studio va a ofrecer sincronizar el proyecto (Gradle Sync) — acepta.
   - Este repo no incluye el binario `gradle-wrapper.jar` (es binario, no se puede generar con archivos de texto); Android Studio lo genera/repara automáticamente en la primera sincronización. Si te pide "Repair Gradle Wrapper" o similar, acepta.
   - Verifica que la sincronización termine sin errores (revisa la pestaña "Build" si falla).
6. **Pendiente — correr en un emulador** (basta uno estándar por ahora, un Huawei real con HMS Core se valida más adelante antes de la demo): botón Run ▶ con un AVD activo. Debe mostrar la pantalla "HuaweiRehab — Fase 0 (scaffold)".

## Verificación en la tablet

En el dispositivo real, con cada nivel: haz 10 repeticiones tocando y soltando índice → medio → anular → meñique, contando en voz alta. El contador debe coincidir con tu conteo, y la fila de dedos del panel debe avanzar con cada dedo. Prueba también que tocar solo el meñique, o saltarse un dedo, NO suma repeticiones (aparece el aviso ámbar de "fuera de orden").

## Dónde vive cada cosa (ver plan completo para el detalle)

```
app/src/main/java/com/huaweirehab/
  core/       # detección (cámara, HMS ML Kit) — Fase 1+
  exercise/   # lógica de ejercicios portada desde Python — Fase 4+
  session/    # persistencia local (Room) — Fase 8+
  cloud/      # sync con Huawei Cloud (GaussDB vía FunctionGraph) — Fase 9+
  ui/         # pantallas (login, menú, mano, muñeca, sesión, historial, guide)
```
