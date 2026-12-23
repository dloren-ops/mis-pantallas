package com.dloren.mispantallas.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appSettingsDataStore by preferencesDataStore(name = "app_settings_prefs")

/** Días de anticipación por defecto para el recordatorio de vencimiento. */
const val DEFAULT_REMINDER_DAYS = 3

/**
 * Mensaje personalizado de WhatsApp, días de anticipación del recordatorio de vencimiento y
 * plataformas que el usuario agregó a la lista.
 */
class AppSettingsPreferences(private val context: Context) {

    private val whatsappMessageKey = stringPreferencesKey("whatsapp_message")
    private val whatsappFooterKey = stringPreferencesKey("whatsapp_footer")
    private val loginChangeMessageKey = stringPreferencesKey("login_change_message")
    private val renewalReminderMessageKey = stringPreferencesKey("renewal_reminder_message")
    private val renewalConfirmationMessageKey = stringPreferencesKey("renewal_confirmation_message")
    private val reminderDaysKey = intPreferencesKey("reminder_days")
    private val savedPlatformsKey = stringSetPreferencesKey("saved_platforms")

    /** Vacío significa "usar el mensaje predeterminado". */
    val whatsappMessage: Flow<String> = context.appSettingsDataStore.data.map { prefs ->
        prefs[whatsappMessageKey] ?: ""
    }

    /** Vacío significa "sin mensaje final". */
    val whatsappFooter: Flow<String> = context.appSettingsDataStore.data.map { prefs ->
        prefs[whatsappFooterKey] ?: ""
    }

    /** Vacío significa "usar el mensaje predeterminado". */
    val loginChangeMessage: Flow<String> = context.appSettingsDataStore.data.map { prefs ->
        prefs[loginChangeMessageKey] ?: ""
    }

    /** Vacío significa "usar el mensaje predeterminado". */
    val renewalReminderMessage: Flow<String> = context.appSettingsDataStore.data.map { prefs ->
        prefs[renewalReminderMessageKey] ?: ""
    }

    /** Vacío significa "usar el mensaje predeterminado". */
    val renewalConfirmationMessage: Flow<String> = context.appSettingsDataStore.data.map { prefs ->
        prefs[renewalConfirmationMessageKey] ?: ""
    }

    val reminderDays: Flow<Int> = context.appSettingsDataStore.data.map { prefs ->
        prefs[reminderDaysKey] ?: DEFAULT_REMINDER_DAYS
    }

    /** En orden alfabético. */
    val savedPlatforms: Flow<List<String>> = context.appSettingsDataStore.data.map { prefs ->
        prefs[savedPlatformsKey].orEmpty().sortedBy { it.lowercase() }
    }

    suspend fun saveWhatsappMessage(message: String) {
        context.appSettingsDataStore.edit { prefs -> prefs[whatsappMessageKey] = message }
    }

    suspend fun saveWhatsappFooter(footer: String) {
        context.appSettingsDataStore.edit { prefs -> prefs[whatsappFooterKey] = footer }
    }

    suspend fun saveLoginChangeMessage(message: String) {
        context.appSettingsDataStore.edit { prefs -> prefs[loginChangeMessageKey] = message }
    }

    suspend fun saveRenewalReminderMessage(message: String) {
        context.appSettingsDataStore.edit { prefs -> prefs[renewalReminderMessageKey] = message }
    }

    suspend fun saveRenewalConfirmationMessage(message: String) {
        context.appSettingsDataStore.edit { prefs -> prefs[renewalConfirmationMessageKey] = message }
    }

    suspend fun saveReminderDays(days: Int) {
        context.appSettingsDataStore.edit { prefs -> prefs[reminderDaysKey] = days.coerceAtLeast(1) }
    }

    suspend fun savePlatform(name: String) {
        context.appSettingsDataStore.edit { prefs ->
            prefs[savedPlatformsKey] = prefs[savedPlatformsKey].orEmpty() + name
        }
    }

    suspend fun removePlatform(name: String) {
        context.appSettingsDataStore.edit { prefs ->
            prefs[savedPlatformsKey] = prefs[savedPlatformsKey].orEmpty() - name
        }
    }
}
