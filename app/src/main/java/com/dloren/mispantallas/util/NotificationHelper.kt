package com.dloren.mispantallas.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.dloren.mispantallas.MainActivity
import com.dloren.mispantallas.R
import com.dloren.mispantallas.data.Account

/**
 * Notificaciones locales de lo que está por vencer o ya venció. Lo de los clientes y lo del
 * proveedor van en avisos separados porque se ven en pantallas distintas: en Renovaciones no salen
 * los clientes de las cuentas sin días de proveedor, ni en Mis Pantallas las cuentas sin clientes.
 * Aparte van el de la licencia del revendedor y el de la copia automática que no se puede guardar.
 */
object NotificationHelper {
    private const val CHANNEL_ID = "renewals"
    private const val RENTALS_NOTIFICATION_ID = 1001
    private const val PROVIDERS_NOTIFICATION_ID = 1002
    private const val LICENSE_NOTIFICATION_ID = 1003
    private const val BACKUP_NOTIFICATION_ID = 1004

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_renewals),
                NotificationManager.IMPORTANCE_DEFAULT
            )
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    /** Pantallas alquiladas por vencer. Al tocarlo se abre Mis Pantallas, con las que vencen antes arriba. */
    fun notifyRentals(context: Context, accounts: List<Account>) = notifyDue(
        context = context,
        id = RENTALS_NOTIFICATION_ID,
        openExtra = MainActivity.EXTRA_OPEN_RENTALS,
        title = R.string.notification_renewals_title,
        multipleBody = R.string.notification_multiple_body,
        accounts = accounts,
        owner = { it.client.label }
    )

    /** Cuentas que toca renovar con el proveedor. Al tocarlo se abre Renovaciones. */
    fun notifyProviders(context: Context, accounts: List<Account>) = notifyDue(
        context = context,
        id = PROVIDERS_NOTIFICATION_ID,
        openExtra = MainActivity.EXTRA_OPEN_RENEWALS,
        title = R.string.notification_providers_title,
        multipleBody = R.string.notification_providers_multiple_body,
        accounts = accounts,
        owner = { it.email.ifBlank { it.client.label } }
    )

    /**
     * La licencia del revendedor, que vence en [expiresAtMillis]; null si no hay que avisar. Al
     * tocarlo se abre Mis Pantallas, donde está el mismo aviso con la fecha.
     */
    fun notifyLicense(context: Context, expiresAtMillis: Long?) {
        if (expiresAtMillis == null) {
            NotificationManagerCompat.from(context).cancel(LICENSE_NOTIFICATION_ID)
            return
        }
        post(
            context = context,
            id = LICENSE_NOTIFICATION_ID,
            openExtra = MainActivity.EXTRA_OPEN_RENTALS,
            title = licenseEndingText(context, expiresAtMillis),
            text = context.getString(R.string.notification_license_body)
        )
    }

    /** Que la copia automática no se está guardando. Al tocarlo se abre Copia de seguridad. */
    fun notifyBackup(context: Context, needsAttention: Boolean) {
        if (!needsAttention) {
            NotificationManagerCompat.from(context).cancel(BACKUP_NOTIFICATION_ID)
            return
        }
        post(
            context = context,
            id = BACKUP_NOTIFICATION_ID,
            openExtra = MainActivity.EXTRA_OPEN_BACKUP,
            title = context.getString(R.string.notification_backup_title),
            text = context.getString(R.string.notification_backup_body)
        )
    }

    private fun notifyDue(
        context: Context,
        id: Int,
        openExtra: String,
        @StringRes title: Int,
        @StringRes multipleBody: Int,
        accounts: List<Account>,
        owner: (Account) -> String
    ) {
        if (accounts.isEmpty()) {
            // El de ayer, si sigue ahí, ya no es cierto.
            NotificationManagerCompat.from(context).cancel(id)
            return
        }
        val text = if (accounts.size == 1) {
            val account = accounts.first()
            val platform = account.platform.ifBlank { context.getString(R.string.notification_generic_platform) }
            context.getString(R.string.notification_single_body, platform, owner(account))
        } else {
            context.getString(multipleBody, accounts.size)
        }
        post(context, id, openExtra, context.getString(title), text)
    }

    private fun post(context: Context, id: Int, openExtra: String, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(openExtra, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            // Distinto en cada aviso: con el mismo, Android los toma por uno solo y los dos
            // abrirían la misma pantalla.
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(id, notification)
    }
}
