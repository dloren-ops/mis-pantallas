# Mis Pantallas — guía para Claude

App Android (Kotlin + Jetpack Compose, Room, Firebase) con la que el dueño gestiona
pantallas/perfiles de streaming (Netflix, Disney+, etc.) que alquila a sus clientes, y
les manda los datos por WhatsApp. Varios revendedores ("clientes" con licencia) usan la
misma app. Ver `README.md` para la arquitectura básica.

## Cómo trabajar con el dueño

- Hablar en **español**, simple y sin tecnicismos: no es programador. Explicar qué
  cambió *desde el uso de la app* (qué pasa al tocar tal botón), no desde el código.
- **No romper lo que ya funciona.** Antes de cambiar algo, revisar qué más usa ese
  código y comprobarlo (compilar + pruebas). Él lo pide explícitamente.
- Cuando pide "hazlo tú", hacer el flujo completo: rama → commit → push → PR → unir.
- Si algo depende de algo externo que no se puede comprobar desde aquí (p. ej. un
  comportamiento de WhatsApp), avisarle y pedirle que lo pruebe en el teléfono
  **antes** de unir, porque unir = publicar a todos sus clientes.

## Ramas y publicación (importante)

- Rama principal: **`feat/app-gestion-pantallas`** (no `main`, que es vieja).
- **Unir un PR a `feat/app-gestion-pantallas` que toque `app/**`, `gradle/**`,
  `*.gradle.kts` o `gradle.properties` publica una actualización automáticamente**
  (`.github/workflows/publicar-actualizacion.yml`): sube la versión sola (1.9 → 1.10…),
  compila el APK firmado, lo sube a Firebase Hosting y avisa a la app por Firestore.
  Los clientes la ven en "Buscar actualizaciones". El título del PR es el texto de
  "qué cambió" que ven los clientes: escribirlo en español claro.
- **No subir la versión a mano** en `app/build.gradle.kts`: lo hace el flujo, que
  después hace un commit `chore: publicar versión X [skip publish]`.
- La llave de firma, `google-services.json` y la cuenta de servicio de Firebase están
  como **secretos en GitHub**. No hacen falta en la PC; no pedirlos ni crear otra llave.
  `tools/publish-update/publish.js` es lo que corre el flujo (también sirve en una PC
  configurada, pero esta no lo está).
- En la PC no hay `gh`. Los PR se crean/unen desde el navegador integrado (sesión de
  GitHub ya iniciada) y `git push` usa el Git Credential Manager.

## Compilar y probar en esta PC

- Los worktrees no traen `local.properties` ni `app/google-services.json` (están en
  `.gitignore`): copiarlos desde `F:\mis-pantallas\` antes de compilar.
- Compilar: `./gradlew.bat :app:compileDebugKotlin`
- Pruebas unitarias: `./gradlew.bat :app:testDebugUnitTest` (en `app/src/test`).

## WhatsApp (`util/WhatsAppHelper.kt`)

Cada cuenta guarda el nombre del cliente (`clientName`) y su WhatsApp (`clientPhone`) aparte;
`data/Client.kt` decide cuándo dos pantallas son del mismo cliente. Al enviar:
- **Número** (cualquier formato, incluso copiado de WhatsApp con caracteres invisibles):
  abre el chat directo con `api.whatsapp.com/send?phone=…`.
- **@usuario** de WhatsApp: abre el chat directo con `wa.me/<usuario>`.
- **Sin WhatsApp, solo con el nombre**: WhatsApp no permite abrir un chat por nombre; se abre
  WhatsApp con el mensaje para elegir el contacto.
- Siempre se intenta primero **WhatsApp Business** (`com.whatsapp.w4b`), luego WhatsApp
  normal, y al final lo que haya. El dueño usa Business.
- Pruebas de cómo se reconoce cada caso: `app/src/test/.../WhatsAppHelperTest.kt`.
