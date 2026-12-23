package com.dloren.mispantallas.util

import com.dloren.mispantallas.data.Account
import com.dloren.mispantallas.data.PausedAccount
import com.dloren.mispantallas.data.Payment
import com.dloren.mispantallas.data.SavedCredential
import com.dloren.mispantallas.data.clientFrom
import org.json.JSONArray
import org.json.JSONObject

/** Todo lo que guarda la app en el teléfono y que tiene que sobrevivir a una reinstalación. */
data class BackupData(
    val accounts: List<Account> = emptyList(),
    val pausedAccounts: List<PausedAccount> = emptyList(),
    val savedCredentials: List<SavedCredential> = emptyList(),
    /** [Payment.accountId] apunta al `id` de la cuenta *dentro del respaldo*. */
    val payments: List<Payment> = emptyList(),
    /** De qué copia automática es (ver [com.dloren.mispantallas.data.AutoBackupState]); vacío si se hizo a mano. */
    val autoBackupId: String = ""
) {
    val isEmpty: Boolean
        get() = accounts.isEmpty() && pausedAccounts.isEmpty() && savedCredentials.isEmpty() && payments.isEmpty()
}

/**
 * Respaldo local en un archivo JSON (exportar/importar desde el teléfono).
 *
 * Versión 2: cuentas, cuentas en pausa, correos guardados y pagos. Sigue leyendo los
 * respaldos de versión 1 (solo `accounts`) y las listas JSON planas de cuentas.
 */
object AccountBackup {

    private const val VERSION = 2

    fun toJson(data: BackupData): String {
        val root = JSONObject()
        root.put("version", VERSION)
        if (data.autoBackupId.isNotBlank()) root.put("autoBackupId", data.autoBackupId)
        root.put("accounts", JSONArray().apply { data.accounts.forEach { put(accountToJson(it)) } })
        root.put("pausedAccounts", JSONArray().apply {
            data.pausedAccounts.forEach {
                put(credentialJson(it.email, it.password, it.note, it.createdAtMillis))
            }
        })
        root.put("savedCredentials", JSONArray().apply {
            data.savedCredentials.forEach {
                put(credentialJson(it.email, it.password, it.note, it.createdAtMillis))
            }
        })
        root.put("payments", JSONArray().apply {
            data.payments.forEach { payment ->
                put(JSONObject().apply {
                    put("accountId", payment.accountId)
                    put("amount", payment.amount)
                    put("dateMillis", payment.dateMillis)
                    put("note", payment.note)
                })
            }
        })
        return root.toString(2)
    }

    /** Como [fromJson], pero null si el texto no es un respaldo. */
    fun fromJsonOrNull(json: String): BackupData? = runCatching { fromJson(json) }.getOrNull()

    fun fromJson(json: String): BackupData {
        val trimmed = json.trim()
        if (trimmed.startsWith("[")) {
            return BackupData(accounts = parseAccounts(JSONArray(trimmed)))
        }
        val root = JSONObject(trimmed)
        return BackupData(
            accounts = parseAccounts(root.getJSONArray("accounts")),
            pausedAccounts = root.optJSONArray("pausedAccounts").objects().map {
                PausedAccount(
                    email = it.optString("email"),
                    password = it.optString("password"),
                    note = it.optString("note"),
                    createdAtMillis = it.optLong("createdAtMillis", System.currentTimeMillis())
                )
            },
            savedCredentials = root.optJSONArray("savedCredentials").objects().map {
                SavedCredential(
                    email = it.optString("email"),
                    password = it.optString("password"),
                    note = it.optString("note"),
                    createdAtMillis = it.optLong("createdAtMillis", System.currentTimeMillis())
                )
            },
            payments = root.optJSONArray("payments").objects().map {
                Payment(
                    accountId = it.optLong("accountId", 0L),
                    amount = it.optDouble("amount", 0.0),
                    dateMillis = it.optLong("dateMillis", System.currentTimeMillis()),
                    note = it.optString("note")
                )
            },
            autoBackupId = root.optString("autoBackupId")
        )
    }

    private fun accountToJson(account: Account) = JSONObject().apply {
        put("id", account.id)
        put("email", account.email)
        put("password", account.password)
        put("profileName", account.profileName)
        put("pin", account.pin)
        put("platform", account.platform)
        put("clientName", account.clientName)
        put("clientPhone", account.clientPhone)
        put("durationDays", account.durationDays)
        put("startDateMillis", account.startDateMillis)
        put("status", account.status)
        put("soldDateMillis", account.soldDateMillis)
        put("renewEveryDays", account.renewEveryDays)
        put("providerStartMillis", account.providerStartMillis)
        put("price", account.price)
    }

    private fun parseAccounts(array: JSONArray): List<Account> = array.objects().map { obj ->
        // Los respaldos de antes de separar el nombre del WhatsApp traen cualquiera de los dos en "clientPhone".
        val client = clientFrom(obj.optString("clientName"), obj.optString("clientPhone"))
        Account(
            // El id original solo sirve para volver a enlazar los pagos al importar;
            // al guardar se inserta como cuenta nueva.
            id = obj.optLong("id", 0L),
            email = obj.optString("email"),
            password = obj.optString("password"),
            profileName = obj.optString("profileName"),
            pin = obj.optString("pin"),
            platform = obj.optString("platform"),
            clientName = client.name,
            clientPhone = client.phone,
            durationDays = obj.optInt("durationDays", 30),
            startDateMillis = obj.optLong("startDateMillis", System.currentTimeMillis()),
            status = obj.optString("status", "SOLD"),
            soldDateMillis = obj.optLong("soldDateMillis", 0L),
            renewEveryDays = obj.optInt("renewEveryDays", 0),
            providerStartMillis = obj.optLong("providerStartMillis", 0L),
            price = obj.optDouble("price", 0.0)
        )
    }

    private fun credentialJson(email: String, password: String, note: String, createdAtMillis: Long) =
        JSONObject().apply {
            put("email", email)
            put("password", password)
            put("note", note)
            put("createdAtMillis", createdAtMillis)
        }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }
}
