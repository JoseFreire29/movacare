# MovaCare en Huawei Cloud CodeArts (gratis)

Con esto el proyecto **usa Huawei Cloud de verdad** desde la fase nacional, sin pagar:

| Servicio | Para qué lo usamos |
|---|---|
| **CodeArts Repo** | Repositorio Git del proyecto (app Android, backend, prototipo Python) |
| **CodeArts Build** | En cada cambio compila la app, corre los **11 tests** y genera el APK |
| **CodeArts Artifact** (Release Repos) | Guarda el APK de cada build |
| **CodeArts Pipeline** (opcional) | Lanza el build solo cada vez que se sube código |

La configuración del build ya está en el repo: [.cloudbuild/build.yml](.cloudbuild/build.yml).

> **Qué cambió en el proyecto para esto**
> - `android/gradlew` + `android/gradle/wrapper/gradle-wrapper.jar`: Gradle Wrapper 8.7 (el build en la nube lo necesita).
> - `android/app/build.gradle.kts`: el plugin de AppGallery Connect se aplica solo si existe `agconnect-services.json`. Ese archivo tiene credenciales y **no se sube**. En tu PC todo sigue igual.
> - `.gitignore`: no se suben los `.docx` (tienen teléfonos y correos), `entregables_sala*/`, `local.properties`, `agconnect-services.json` ni las carpetas `build/`.

---

## Paso a paso

### 1. Cuenta de Huawei Cloud (≈15 min, una sola vez)

1. Regístrate en <https://www.huaweicloud.com/intl/es-us/> con el correo del líder.
2. Completa la verificación de identidad si te la pide.
3. Entra a la **Consola**. Arriba a la izquierda elige una región donde aparezca **CodeArts**. Prueba primero **LA-Santiago** o **LA-Mexico City2**; si no está, usa **AP-Singapore**. Para CodeArts la región da igual.

### 2. Activar CodeArts gratis (≈3 min)

1. En la consola busca **CodeArts** → **Buy Package** (o *Try Free*).
2. Elige la edición **Free** → acepta la declaración → **Subscribe**. **No debe pedir pago.** Si te pide pagar, para ahí y avísame.

### 3. Crear el proyecto y el repositorio (≈3 min)

1. En CodeArts: **Create Project** → plantilla **Scrum** (o *Blank*) → nombre: `MovaCare`.
2. Dentro del proyecto: **Code → Repo → New Repository** → nombre `movacare`. **No marques** "Generate README" ni `.gitignore`: el repositorio debe quedar vacío.
3. Ve a tu perfil (arriba a la derecha) → **HTTPS Password** (o *Repo Settings → HTTPS Password*) y crea una contraseña para Git. Es distinta de la de tu cuenta.
4. En el repositorio, botón **Clone/Download → HTTPS**, y copia la URL. En esta guía aparece como `URL_DEL_REPO`.

### 4. Subir el código (≈3 min)

En **PowerShell**, uno por uno. El repositorio Git local ya está inicializado.

```powershell
cd C:\Users\josea\Documents\HuaweiRehab
```
```powershell
git config user.name "Tu Nombre"
```
```powershell
git config user.email "tu-correo@udla.edu.ec"
```
```powershell
git add .
```
```powershell
git commit -m "MovaCare: app Android, backend Huawei Cloud y build CodeArts"
```
```powershell
git remote add origin URL_DEL_REPO
```
```powershell
git push -u origin main
```

Al hacer `push` te pide usuario y contraseña: usa tu usuario de Huawei Cloud y la **HTTPS Password** del paso 3.

### 5. Crear el build (≈5 min)

1. En el proyecto: **CI/CD → Build → Create Task**.
2. **Code source:** Repo → repositorio `movacare` → rama `main`.
3. **Build template / método:** elige **Build with code / YAML**. Así usa nuestro `.cloudbuild/build.yml`. Si no aparece esa opción, elige *Blank* y agrega la acción **Build with Android**: JDK **17**, Gradle cualquiera, y en *Commands* pega lo que está bajo `command:` en `.cloudbuild/build.yml`.
4. Guarda y pulsa **Run**.
5. Espera de 5 a 10 minutos. En el log debe aparecer:
   - `BUILD SUCCESSFUL`
   - la tarea `testDebugUnitTest` (los 11 tests)
   - el paso `publicar-apk` con `MovaCare-debug.apk`
6. El APK queda en **Artifact → Release Repos**.

### 6. (Opcional) Build automático en cada cambio

**CI/CD → Pipeline → Create Pipeline** → fuente: repo `movacare`, rama `main` → agrega la tarea de build del paso 5 → en **Triggers** activa *Code commit*. Desde ahí, cada `git push` compila y prueba solo.

### 7. Capturas para el Entry Form y las slides

Saca capturas de:
- El repositorio en CodeArts Repo (lista de carpetas).
- El build en verde, con el log que muestra `BUILD SUCCESSFUL` y los tests.
- El APK en Release Repos.
- (Si lo hiciste) El pipeline con el trigger de commit.

---

## Si el build falla

| Error en el log | Qué hacer |
|---|---|
| `SDK location not found` o `Failed to find target android-34` | La imagen no trae Android SDK 34. Mándame el log y ajusto el `build.yml`. |
| `Could not resolve com.huawei.hms...` | Problema de red con el repo Maven de Huawei. Vuelve a ejecutar el build. |
| `Permission denied: ./gradlew` | Ya está cubierto con `chmod +x`. Si igual sale, avísame. |
| Falla un test | Es una falla real del código: el build hace su trabajo. Mándame el log. |

Para cualquier otro error, copia las últimas 30 líneas del log y me las pasas.

## Después (fase regional)

Con los créditos de Huawei Cloud que da el concurso a los equipos que pasan, se despliega el panel del fisioterapeuta en ECS siguiendo [cloud/README.md](cloud/README.md). El código ya está listo.
