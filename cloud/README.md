# MovaCare Cloud: backend en Huawei Cloud

Servidor en **Huawei Cloud ECS / Flexus** (región **LA-Santiago**) que:

1. Recibe de la app el resumen de cada sesión (`POST /api/sessions`, con API key). Solo números, nunca video.
2. Muestra el **panel web del fisioterapeuta** (`http://IP/`, con usuario y contraseña): pacientes, puntuación por sesión, adherencia semanal, repeticiones vs. objetivo, tiempo por dedo e historial. Se actualiza solo cada 10 s.

```
Tablet (MovaCare + Huawei ML Kit) ──HTTP POST /api/sessions──▶ ECS/Flexus LA-Santiago
                                                               ├─ FastAPI (Python) + uvicorn (systemd)
                                                               ├─ SQLite (/opt/movacare/data)
                                                               └─ Panel web del fisioterapeuta
```

Archivos:

| Archivo | Qué hace |
|---|---|
| `app/main.py` | API (FastAPI) + base de datos SQLite |
| `app/static/index.html` | Panel web del fisioterapeuta |
| `deploy/install.sh` | Instala o actualiza todo en el servidor y genera las claves |
| `deploy/movacare.service` | Servicio systemd (arranca solo al reiniciar el servidor) |
| `deploy/smoke_test.sh` | Prueba rápida del backend en el servidor |

---

## Paso a paso

### 1. Crear la cuenta de Huawei Cloud (≈15 min)

1. Entra a <https://www.huaweicloud.com/intl/es-us/> → **Registrarse**. Usa el correo del líder del equipo.
2. Completa la **verificación de identidad**. Pide una tarjeta de crédito o débito; no cobra si usas la prueba gratis, pero revisa lo que diga la pantalla antes de aceptar.
3. Arriba a la derecha, cambia la región a **LA-Santiago**.

> La promoción de prueba gratis termina el **31/12/2026**, así que conviene hacerlo esta semana: <https://activity.huaweicloud.com/intl/en-us/free_packages/>

### 2. Crear el servidor (≈10 min)

En la consola busca **Flexus L Instance** (más simple) o **Elastic Cloud Server (ECS)**:

- **Región:** LA-Santiago
- **Imagen:** **Ubuntu 22.04** o **24.04** (64 bit)
- **Tamaño:** 1–2 vCPU, 2 GiB de RAM (el más pequeño basta)
- **IP pública (EIP):** sí. Flexus L ya la incluye; en ECS marca "Auto assign" con bandwidth de 1–5 Mbit/s.
- **Login:** contraseña. Pon una contraseña fuerte para `root` y **guárdala**.

Cuando esté en "Running", **copia la IP pública**. En esta guía aparece como `IP`.

### 3. Abrir los puertos (≈3 min)

En el servidor → pestaña **Security Group** (ECS) o **Firewall** (Flexus) → **Inbound rules** → agrega:

| Protocolo | Puerto | Origen | Para qué |
|---|---|---|---|
| TCP | 22 | 0.0.0.0/0, o mejor solo tu IP | Entrar por SSH |
| TCP | 80 | 0.0.0.0/0 | App + panel web |

### 4. Subir el código e instalar (≈5 min)

En **PowerShell** en tu PC (reemplaza `IP` por la IP del servidor):

```powershell
scp -r C:\Users\josea\Documents\HuaweiRehab\cloud root@IP:/root/
```

```powershell
ssh root@IP
```

Ya dentro del servidor:

```bash
cd /root/cloud && bash deploy/install.sh
```

Al final imprime algo así. **Cópialo y guárdalo**, que no se vuelve a generar:

```
 Panel web:   http://IP/
 Usuario:     fisio
 Contraseña:  xxxxxxxxxxxxxxxx

 Para la app (android/local.properties):
   movacare.cloudUrl=http://IP
   movacare.cloudApiKey=xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx
```

(Si lo pierdes: `cat /etc/movacare.env` en el servidor.)

### 5. Probar el backend (≈1 min)

Todavía en el servidor:

```bash
bash deploy/smoke_test.sh
```

Debe mostrar `{"status":"ok"...}`, dos `401` (sin clave = rechazado), `stored: true` y luego `stored: false` (no duplica), y terminar con **"Todo bien"**.

Abre `http://IP/` en el navegador de tu PC e ingresa con `fisio` y la contraseña. Verás el panel vacío.

### 6. Conectar la app (≈5 min)

1. Abre `android/local.properties` (está en `.gitignore`, no se sube al repo) y agrega al final las dos líneas que imprimió `install.sh`:
   ```
   movacare.cloudUrl=http://IP
   movacare.cloudApiKey=la-clave-larga
   ```
2. En Android Studio: **Sync Project** y luego **Run ▶** en la MatePad.
3. En la app, pantalla **Inicio** → tarjeta **"Huawei Cloud · Panel del fisioterapeuta"** → **Nombre** → escribe el nombre del paciente → Guardar.
4. Haz una sesión de ejercicio. Al terminar se sube sola. La tarjeta debe decir **"Todo sincronizado"**.
5. Mira el panel `http://IP/`: en menos de 10 s aparece el paciente con su sesión.

Las sesiones que ya estaban guardadas en la tablet también se suben la primera vez.

### 7. Para la demo y el formulario

- Pon la tablet y el panel web lado a lado: haces la sesión y el panel se actualiza solo. Esa es la demo de "Huawei Cloud en acción".
- Saca capturas del panel para el Entry Form y las slides.
- En el Entry Form, cambia "Huawei Cloud ECS (regional stage) … to be deployed" por **"deployed on Huawei Cloud ECS"** solo cuando el servidor esté funcionando de verdad. Mientras tanto, el formulario dice que se desplegará en la fase regional.

---

## Mantenimiento

**Actualizar el código** (conserva claves y datos):

```powershell
scp -r C:\Users\josea\Documents\HuaweiRehab\cloud root@IP:/root/
```
```bash
ssh root@IP "cd /root/cloud && bash deploy/install.sh"
```

**Ver logs en vivo:** `journalctl -u movacare -f`

**Respaldar los datos:** `scp root@IP:/opt/movacare/data/movacare.db .`

## Problemas comunes

| Síntoma | Causa probable | Solución |
|---|---|---|
| La app dice "No se pudo conectar (…timeout…)" | Puerto 80 cerrado | Revisa el paso 3 |
| La app dice "API key rechazada" | Clave mal copiada en `local.properties` | Cópiala de `cat /etc/movacare.env`, Sync y Run de nuevo |
| La tarjeta dice "Sin configurar" | Faltan las líneas en `local.properties` o no hiciste Sync | Paso 6 |
| El panel pide contraseña una y otra vez | Contraseña incorrecta | `cat /etc/movacare.env` en el servidor |
| `install.sh` falla con "Python 3.10" | Imagen vieja | Recrea el servidor con Ubuntu 22.04 / 24.04 |

## Siguientes mejoras (para la regional)

- **HTTPS** con dominio + Caddy o Nginx. Después, en la app, cambia `cleartextTrafficPermitted` a `false` en `res/xml/network_security_config.xml`.
- Pasar de SQLite a **Huawei Cloud RDS for MySQL** (solo cambia la capa `db()` de `main.py`).
- Informe automático con IA para el fisioterapeuta usando **ModelArts Studio (MaaS)**.
