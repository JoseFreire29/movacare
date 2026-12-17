# MovaCare

**Rehabilitación de mano, muñeca y codo en casa con IA en el dispositivo Huawei.**
*Home-based upper-limb rehabilitation powered by on-device AI on Huawei devices.*

Proyecto del equipo **Layer8** (Universidad de las Américas, Ecuador) para la **Huawei ICT Competition – Innovation Competition (Latin America)**.

## Qué hace

1. El paciente hace ejercicios frente a la cámara de su tablet o teléfono Huawei: **oposición secuencial del pulgar**, **desviación lateral de muñeca** y **flexión y extensión de codo**.
2. **Huawei HMS ML Kit** analiza el movimiento en tiempo real, dentro del dispositivo: **Hand Keypoint Detection** (21 puntos de la mano) para el pulgar y la muñeca, y **Skeleton Detection** (14 articulaciones del cuerpo) para el codo. El video nunca sale del equipo.
3. La app cuenta las repeticiones y mide la calidad del movimiento: el orden y el tiempo de cada dedo en el pulgar, y el rango de movimiento en grados en muñeca y codo. Al terminar muestra la puntuación y guarda el historial.
4. Solo el resumen numérico de cada sesión se sincroniza con el backend. El fisioterapeuta lo ve en un **panel web**.

## Estructura del repositorio

| Carpeta | Contenido |
|---|---|
| [`android/`](android/) | App Android (Kotlin, Jetpack Compose, CameraX, HMS ML Kit, AppGallery Connect) y 20 tests unitarios |
| [`cloud/`](cloud/) | Backend (Python, FastAPI) y panel web del fisioterapeuta, con instalador para Huawei Cloud ECS |
| [`.cloudbuild/`](.cloudbuild/) | Build en Huawei Cloud CodeArts: compila el APK, corre los tests y publica el APK |
| [`HUAWEI_CLOUD_CODEARTS.md`](HUAWEI_CLOUD_CODEARTS.md) | Guía para configurar CodeArts Repo, Build, Pipeline y Release Repos |

## Huawei Cloud

- **En uso: Huawei Cloud CodeArts.** El código está en CodeArts Repo. En cada `push`, CodeArts Pipeline lanza CodeArts Build, que compila el APK y corre los tests. El APK queda en CodeArts Release Repos.
- **Fase regional: Huawei Cloud ECS.** El backend y el panel web ya están implementados ([`cloud/`](cloud/)). Se desplegarán en ECS con los recursos de Huawei Cloud que reciben los equipos de la fase regional.

## Compilar la app

Requisitos: Android Studio o JDK 17+, y un dispositivo Huawei con HMS Core. ML Kit usa librerías ARM, así que no corre en emuladores x86.

1. Descarga `agconnect-services.json` de tu proyecto en AppGallery Connect y cópialo a `android/app/`. No se sube al repo.
2. Para sincronizar con el backend (opcional), agrega a `android/local.properties`:
   ```properties
   movacare.cloudUrl=http://IP_DEL_SERVIDOR
   movacare.cloudApiKey=CLAVE_DEL_SERVIDOR
   ```
3. Compila y corre los tests:
   ```bash
   cd android
   ./gradlew testDebugUnitTest assembleDebug
   ```

Para instalar el backend y el panel, sigue [`cloud/README.md`](cloud/README.md).

## Privacidad

- El video se procesa solo en el dispositivo y nunca se envía.
- Al backend solo llegan números: repeticiones, tiempos y puntuación.
- Las credenciales (`agconnect-services.json`, `local.properties`, `.env`) están en `.gitignore`.

## Licencia

[MIT](LICENSE). Las librerías de Huawei (HMS ML Kit, AppGallery Connect) mantienen sus propias licencias.
