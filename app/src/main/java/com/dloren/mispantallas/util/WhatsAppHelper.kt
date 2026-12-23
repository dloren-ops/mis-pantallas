package com.dloren.mispantallas.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.dloren.mispantallas.R
import com.dloren.mispantallas.data.Account
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Utilidades para enviar y recibir datos de cuentas mediante WhatsApp.
 *
 * El mensaje usa un formato "clave: valor" por línea, lo que permite tanto que
 * sea legible para el cliente como que la app pueda volver a parsearlo cuando se
 * comparte de vuelta hacia la app.
 */
object WhatsAppHelper {

    private val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    // Etiquetas usadas en el mensaje (deben coincidir con el parser).
    private const val L_PLATFORM = "Plataforma"
    private const val L_EMAIL = "Correo"
    private const val L_PASSWORD = "Contraseña"
    private const val L_PROFILE = "Perfil"
    private const val L_PIN = "PIN"
    private const val L_DURATION = "Duración (días)"
    private const val L_START = "Inicio"
    private const val L_END = "Vence"

    /**
     * Construye el mensaje de texto con los datos de la cuenta. [customHeader] y
     * [customFooter] son el encabezado y el mensaje final configurados en Ajustes;
     * si vienen vacíos se usa el mensaje predeterminado (encabezado) o directamente
     * no se agrega nada (mensaje final).
     */
    fun buildMessage(
        context: Context,
        account: Account,
        customHeader: String = "",
        customFooter: String = ""
    ): String {
        val header = customHeader.ifBlank { context.getString(R.string.default_whatsapp_message) }
        val sb = StringBuilder()
        sb.appendLine(header)
        sb.appendLine()
        if (account.platform.isNotBlank()) sb.appendLine("$L_PLATFORM: ${account.platform}")
        if (account.email.isNotBlank()) sb.appendLine("$L_EMAIL: ${account.email}")
        if (account.password.isNotBlank()) sb.appendLine("$L_PASSWORD: ${account.password}")
        if (account.profileName.isNotBlank()) sb.appendLine("$L_PROFILE: ${account.profileName}")
        if (account.pin.isNotBlank()) sb.appendLine("$L_PIN: ${account.pin}")
        sb.appendLine("$L_DURATION: ${account.durationDays}")
        sb.appendLine("$L_START: ${dateFormat.format(Date(account.startDateMillis))}")
        sb.appendLine("$L_END: ${dateFormat.format(Date(account.endDateMillis))}")
        if (customFooter.isNotBlank()) {
            sb.appendLine()
            sb.appendLine(customFooter)
        }
        return sb.toString().trim()
    }

    /**
     * Construye el mensaje de saludo + pregunta de renovación para un cliente cuya
     * pantalla está por vencer (o ya venció). [customMessage] es la plantilla
     * configurada en Ajustes (admite los tokens {plataforma} y {fecha}); si viene
     * vacía se usa la plantilla predeterminada.
     */
    fun buildRenewalReminderMessage(
        context: Context,
        account: Account,
        customMessage: String = ""
    ): String {
        val template = customMessage.ifBlank { context.getString(R.string.default_renewal_reminder_message) }
        return fillTemplate(context, template, account)
    }

    /** Cambia los tokens {plataforma} y {fecha} de [template] por los de [account]. */
    private fun fillTemplate(context: Context, template: String, account: Account): String {
        val platformPhrase = if (account.platform.isNotBlank()) {
            context.getString(R.string.renewal_reminder_platform_phrase, account.platform)
        } else {
            context.getString(R.string.renewal_reminder_platform_phrase_generic)
        }
        val dateStr = dateFormat.format(Date(account.endDateMillis))
        return template
            .replace("{plataforma}", platformPhrase)
            .replace("{fecha}", dateStr)
    }

    /** Abre WhatsApp con el mensaje de recordatorio de renovación para el cliente de [account]. */
    fun sendRenewalReminder(
        context: Context,
        account: Account,
        customMessage: String = ""
    ) {
        sendText(context, account.clientPhone, buildRenewalReminderMessage(context, account, customMessage))
    }

    /**
     * Abre WhatsApp para confirmarle al cliente de [account] hasta cuándo quedó renovada.
     * [customMessage] es la plantilla de Ajustes, con los mismos tokens que la de recordatorio.
     */
    fun sendRenewalConfirmation(
        context: Context,
        account: Account,
        customMessage: String = ""
    ) {
        val template = customMessage.ifBlank { context.getString(R.string.default_renewal_confirmation_message) }
        sendText(context, account.clientPhone, fillTemplate(context, template, account))
    }

    /**
     * Abre WhatsApp con el mensaje prellenado. Si la cuenta tiene teléfono del
     * cliente, abre el chat directo; si no, abre el selector de contacto.
     */
    fun sendToWhatsApp(
        context: Context,
        account: Account,
        customHeader: String = "",
        customFooter: String = ""
    ) {
        sendText(context, account.clientPhone, buildMessage(context, account, customHeader, customFooter))
    }

    /**
     * Construye un único mensaje con los datos de varias cuentas (p. ej. 2 de Netflix y
     * 1 de Disney+ para el mismo cliente). El encabezado y el mensaje final salen una sola
     * vez. Si todas las cuentas comparten duración y fechas, se muestran juntas al final;
     * si no, cada cuenta lleva las suyas.
     */
    fun buildMultiMessage(
        context: Context,
        accounts: List<Account>,
        customHeader: String = "",
        customFooter: String = ""
    ): String {
        if (accounts.size == 1) return buildMessage(context, accounts.first(), customHeader, customFooter)
        val header = customHeader.ifBlank { context.getString(R.string.default_whatsapp_message) }
        val sharedDates = accounts.map {
            Triple(it.durationDays, dateFormat.format(Date(it.startDateMillis)), dateFormat.format(Date(it.endDateMillis)))
        }.distinct().size == 1
        val sb = StringBuilder()
        sb.appendLine(header)
        accounts.forEach { account ->
            sb.appendLine()
            sb.appendLine("🔹 ${account.platform.ifBlank { L_PLATFORM }}")
            if (account.email.isNotBlank()) sb.appendLine("$L_EMAIL: ${account.email}")
            if (account.password.isNotBlank()) sb.appendLine("$L_PASSWORD: ${account.password}")
            if (account.profileName.isNotBlank()) sb.appendLine("$L_PROFILE: ${account.profileName}")
            if (account.pin.isNotBlank()) sb.appendLine("$L_PIN: ${account.pin}")
            if (!sharedDates) appendDates(sb, account)
        }
        if (sharedDates) {
            sb.appendLine()
            appendDates(sb, accounts.first())
        }
        if (customFooter.isNotBlank()) {
            sb.appendLine()
            sb.appendLine(customFooter)
        }
        return sb.toString().trim()
    }

    private fun appendDates(sb: StringBuilder, account: Account) {
        sb.appendLine("$L_DURATION: ${account.durationDays}")
        sb.appendLine("$L_START: ${dateFormat.format(Date(account.startDateMillis))}")
        sb.appendLine("$L_END: ${dateFormat.format(Date(account.endDateMillis))}")
    }

    /** Abre WhatsApp con un solo mensaje que contiene todas las [accounts], hacia [phone]. */
    fun sendMultipleToWhatsApp(
        context: Context,
        accounts: List<Account>,
        phone: String,
        customHeader: String = "",
        customFooter: String = ""
    ) {
        if (accounts.isEmpty()) return
        sendText(context, phone, buildMultiMessage(context, accounts, customHeader, customFooter))
    }

    /** Cantidad de dígitos que debe tener, como mínimo, un teléfono real con código de país. */
    private const val MIN_PHONE_DIGITS = 8

    /** WhatsApp Business primero (es el que se usa para atender clientes), luego el normal. */
    private const val PKG_WHATSAPP_BUSINESS = "com.whatsapp.w4b"
    private const val PKG_WHATSAPP = "com.whatsapp"

    /**
     * Devuelve los dígitos de [raw] solo si el texto realmente *es* un teléfono, con una
     * cantidad razonable de dígitos. Se ignora cualquier signo de formato (espacios,
     * espacios duros, puntos, guiones, paréntesis, "+", y los caracteres invisibles que
     * WhatsApp agrega al copiar un número). Si es un alias/@usuario (aunque tenga números
     * mezclados, como "@Marisol116") devuelve cadena vacía, para no armar un link de
     * WhatsApp con esos dígitos sueltos.
     */
    internal fun extractPhoneDigits(raw: String): String {
        val significant = raw.filter { it.isLetterOrDigit() || it == '@' }
        if (significant.isEmpty() || !significant.all { it in '0'..'9' }) return ""
        return if (significant.length >= MIN_PHONE_DIGITS) significant else ""
    }

    /** true si con [raw] se puede abrir el chat directo: es un número o un @usuario. */
    internal fun isContact(raw: String): Boolean =
        extractPhoneDigits(raw).isNotEmpty() || extractUsername(raw).isNotEmpty()

    /** Formato de un nombre de usuario de WhatsApp: letras, números, "." y "_". */
    private val WHATSAPP_USERNAME = Regex("[A-Za-z0-9._]{3,35}")

    /**
     * Si [raw] es un nombre de usuario de WhatsApp escrito con "@" (p. ej. "@Marisol116"),
     * devuelve el usuario sin la "@"; si no, cadena vacía. Solo se acepta con "@" delante,
     * para no confundir un nombre común de contacto ("Marisol") con un usuario.
     */
    internal fun extractUsername(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("@")) return ""
        val user = trimmed.removePrefix("@")
        if (!WHATSAPP_USERNAME.matches(user) || user.none { it.isLetter() }) return ""
        return user
    }

    /** Abre [uri] en WhatsApp Business, luego en WhatsApp normal, y si no en lo que haya. */
    private fun openInWhatsApp(context: Context, uri: Uri): Boolean = startFirstAvailable(
        context,
        listOf(
            Intent(Intent.ACTION_VIEW, uri).setPackage(PKG_WHATSAPP_BUSINESS),
            Intent(Intent.ACTION_VIEW, uri).setPackage(PKG_WHATSAPP),
            Intent(Intent.ACTION_VIEW, uri)
        )
    )

    /** Intenta abrir cada intent en orden; devuelve true con el primero que funcione. */
    private fun startFirstAvailable(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            try {
                context.startActivity(intent)
                return true
            } catch (e: ActivityNotFoundException) {
                // Esa app no está instalada: probar con la siguiente.
            }
        }
        return false
    }

    /**
     * Abre WhatsApp con un texto arbitrario, sin depender de una [Account]. Se prioriza
     * WhatsApp Business; si no está instalado se usa WhatsApp normal.
     */
    fun sendText(context: Context, phone: String, message: String) {
        val cleanPhone = extractPhoneDigits(phone)
        val username = if (cleanPhone.isBlank()) extractUsername(phone) else ""

        val opened = if (cleanPhone.isNotBlank()) {
            // Chat directo con el número del cliente.
            openInWhatsApp(
                context,
                Uri.parse("https://api.whatsapp.com/send?phone=$cleanPhone&text=${Uri.encode(message)}")
            )
        } else if (username.isNotBlank()) {
            // Chat directo con el nombre de usuario de WhatsApp del cliente (@usuario).
            openInWhatsApp(
                context,
                Uri.parse("https://wa.me/$username?text=${Uri.encode(message)}")
            )
        } else {
            // Nombre común de contacto: WhatsApp no permite abrir un chat por nombre,
            // así que se abre WhatsApp con el mensaje para elegir el contacto.
            fun share(pkg: String?) = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                if (pkg != null) setPackage(pkg)
            }
            startFirstAvailable(
                context,
                listOf(
                    share(PKG_WHATSAPP_BUSINESS),
                    share(PKG_WHATSAPP),
                    Intent.createChooser(share(null), null)
                )
            )
        }

        if (!opened) {
            Toast.makeText(
                context,
                R.string.whatsapp_not_installed,
                Toast.LENGTH_LONG
            ).show()
        }
    }

    /**
     * Intenta extraer los datos de una cuenta desde un texto compartido.
     * Reconoce el formato "etiqueta: valor" generado por [buildMessage] y también
     * variantes comunes (email, contraseña, etc.). Devuelve null si no logra
     * identificar ningún campo.
     */
    fun parseSharedText(text: String?): Account? {
        if (text.isNullOrBlank()) return null

        var email = ""
        var password = ""
        var profile = ""
        var pin = ""
        var platform = ""
        var duration: Int? = null
        var matchedAny = false

        text.lines().forEach { rawLine ->
            val line = rawLine.trim()
            val sepIndex = line.indexOf(':')
            if (sepIndex <= 0) return@forEach
            val key = line.substring(0, sepIndex).trim().lowercase(Locale.getDefault())
            val value = line.substring(sepIndex + 1).trim()
            if (value.isEmpty()) return@forEach

            when {
                key.contains("correo") || key.contains("email") || key.contains("mail") ||
                    key.contains("usuario") || key.contains("user") -> {
                    email = value; matchedAny = true
                }
                key.contains("contrase") || key.contains("password") || key.contains("clave") ||
                    key.contains("pass") -> {
                    password = value; matchedAny = true
                }
                key.contains("perfil") || key.contains("profile") -> {
                    profile = value; matchedAny = true
                }
                key.contains("pin") -> {
                    pin = value; matchedAny = true
                }
                key.contains("plataforma") || key.contains("platform") ||
                    key.contains("servicio") -> {
                    platform = value; matchedAny = true
                }
                key.contains("duraci") || key.contains("dias") || key.contains("días") ||
                    key.contains("days") -> {
                    Regex("\\d+").find(value)?.value?.toIntOrNull()?.let {
                        duration = it; matchedAny = true
                    }
                }
            }
        }

        if (!matchedAny) return null

        return Account(
            email = email,
            password = password,
            profileName = profile,
            pin = pin,
            platform = platform,
            durationDays = duration ?: 30
        )
    }
}
