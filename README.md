# Mis Pantallas

Aplicación Android (Kotlin + Jetpack Compose) para gestionar cuentas/perfiles de
plataformas de streaming en alquiler (Netflix, Disney+, etc.).

## Funcionalidades

- **Guardar datos de cuenta**: correo, contraseña, nombre de perfil, PIN,
  plataforma, nombre y WhatsApp del cliente, y duración del alquiler.
- **Cuenta regresiva**: cada cuenta muestra los días restantes hasta el
  vencimiento, con colores (verde / naranja / rojo) según cuánto falte.
- **Renovar**: suma los días al alquiler, anota el pago y le confirma al cliente
  por WhatsApp hasta cuándo quedó.
- **Enviar por WhatsApp**: comparte los datos al cliente con un mensaje
  predeterminado. Si se carga el número del cliente abre el chat directo
  (`wa.me`), si no, abre el selector de WhatsApp.
- **Avisar los datos nuevos**: al cambiar la contraseña de una cuenta, ofrece
  mandársela por WhatsApp a cada cliente que la usa.
- **Recibir por compartir**: desde WhatsApp (u otra app) podés usar "Compartir"
  hacia *Mis Pantallas* y la app intenta detectar los datos automáticamente y
  prellenar el formulario para guardarlos.
- **Avisos diarios**: lo que está por vencer con los clientes y con el proveedor,
  la licencia del revendedor y la copia automática si no se puede guardar.
- **Copia de seguridad**: en un archivo que elige el usuario (Google Drive, el
  teléfono…). La automática se actualiza al salir de la app y se revisa una vez al
  día; también se puede exportar, enviar por correo e importar a mano.

## Arquitectura

- **UI**: Jetpack Compose + Material 3, navegación con Navigation Compose.
- **Estado**: `AccountViewModel` (AndroidViewModel) expone un `StateFlow` con la
  lista de cuentas.
- **Persistencia**: Room (`Account`, `AccountDao`, `AppDatabase`,
  `AccountRepository`).
- **WhatsApp**: `util/WhatsAppHelper` arma y parsea el mensaje de texto.

```
app/src/main/java/com/dloren/mispantallas/
├── MainActivity.kt          # Navegación + manejo del intent de "Compartir"
├── data/                    # Room: entidad, DAO, base de datos, repositorio
├── ui/                      # Pantallas Compose + ViewModel + tema
└── util/WhatsAppHelper.kt   # Envío y parseo de mensajes de WhatsApp
```

## Cómo compilar

Requiere **Android Studio** (o el SDK de Android) y **JDK 17**.

1. Abrir el proyecto en Android Studio.
2. Dejar que sincronice Gradle.
3. Ejecutar en un emulador o dispositivo (minSdk 24, targetSdk 34).

Por línea de comandos:

```bash
./gradlew assembleDebug
```

> Nota: el formato del mensaje de WhatsApp usa pares `etiqueta: valor`. Eso hace
> que el mensaje sea legible para el cliente y, a la vez, permite que la app lo
> vuelva a interpretar cuando se comparte de regreso.
