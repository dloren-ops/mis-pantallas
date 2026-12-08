# Publicar una actualización

Automatiza: subir versión → compilar APK firmado → desplegar a Firebase Hosting → avisar a la app (Firestore).

Se usa Firebase Hosting (no Storage) para no depender del plan Blaze/tarjeta de crédito: Hosting
funciona en el plan gratuito Spark.

## Configuración (una sola vez)

1. Instalar dependencias:
   ```
   cd tools\publish-update
   npm install
   ```
2. Generar la clave de servicio de Firebase: consola de Firebase → ⚙️ **Configuración del proyecto** →
   pestaña **Cuentas de servicio** → **Generar nueva clave privada**. Se descarga un `.json`.
3. Guardar ese archivo como:
   ```
   C:\Users\<tu usuario>\keystores\mispantallas-firebase-adminsdk.json
   ```
   (o pasarle otra ruta con `--service-account`, o definir la variable de entorno
   `MISPANTALLAS_SERVICE_ACCOUNT`).

   **No subir nunca ese archivo a git** — da acceso administrador a Firestore.
4. Iniciar sesión con la CLI de Firebase (una sola vez, abre el navegador):
   ```
   firebase login
   ```

## Uso

Desde la raíz del proyecto:

```
node tools\publish-update\publish.js --version-name "1.1" --changelog "Corrige el recordatorio de vencimiento"
```

Esto:
- Sube `versionCode` (+1 automático) y `versionName` en `app/build.gradle.kts`.
- Corre `gradlew assembleRelease` (usa la keystore ya configurada en `~/.gradle/gradle.properties`).
- Despliega el APK a Firebase Hosting (`https://mispantallas.web.app/updates/mispantallas-v<versionCode>.apk`, público).
- Escribe `app_config/update` en Firestore con versionCode, versionName, apkUrl y changelog.

Cuando cada cliente abra o reabra la app, va a ver el aviso de actualización.

### Opciones útiles

- `--version-code 5` — fijar un número de versión en vez de autoincrementar.
- `--skip-build` — si ya compilaste el APK y solo querés resubirlo/actualizar Firestore.

## Publicar sin la PC (GitHub Actions)

El flujo `.github/workflows/publicar-actualizacion.yml` hace todo lo anterior en los servidores
de GitHub:

- **Solo:** cada vez que se une un cambio de la app a `feat/app-gestion-pantallas`. La versión sube
  sola (`1.5` → `1.6`) y el texto de la novedad es el título del pull request.
- **A mano:** en GitHub → pestaña **Actions** → **Publicar actualización** → **Run workflow**
  (se puede elegir nombre de versión y texto de la novedad).

Al terminar guarda la nueva versión en `app/build.gradle.kts` con un commit automático.

### Secretos que hay que cargar una sola vez

GitHub → repositorio → **Settings** → **Secrets and variables** → **Actions** → **New repository secret**:

| Secreto | Qué poner |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | La llave de firma (`.jks`) en base64. En PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("C:\ruta\a\la\llave.jks")) \| Set-Clipboard` |
| `ANDROID_KEYSTORE_PASSWORD` | `MISPANTALLAS_RELEASE_STORE_PASSWORD` de `~/.gradle/gradle.properties` |
| `ANDROID_KEY_ALIAS` | `MISPANTALLAS_RELEASE_KEY_ALIAS` |
| `ANDROID_KEY_PASSWORD` | `MISPANTALLAS_RELEASE_KEY_PASSWORD` |
| `GOOGLE_SERVICES_JSON` | Todo el contenido de `app/google-services.json` |
| `FIREBASE_SERVICE_ACCOUNT` | Todo el contenido de `mispantallas-firebase-adminsdk.json` |

Si el paso de Firebase Hosting falla por permisos, en Google Cloud → IAM darle a la cuenta de
servicio `firebase-adminsdk-…` el rol **Administrador de Firebase Hosting**.

**Guardá una copia de la llave de firma fuera de la PC** (por ejemplo en Google Drive o un pendrive):
si se pierde, las actualizaciones no se pueden instalar encima de la app que ya tienen los celulares.
