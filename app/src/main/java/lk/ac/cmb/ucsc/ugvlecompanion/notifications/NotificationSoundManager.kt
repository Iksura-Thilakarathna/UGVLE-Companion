package lk.ac.cmb.ucsc.ugvlecompanion.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import lk.ac.cmb.ucsc.ugvlecompanion.R

enum class NotificationSoundOption(
    val id: String,
    val label: String,
    val channelId: String
) {
    SOFT_CHIME(
        id = "soft_chime",
        label = "Soft Chime",
        channelId = "ugvle_diag_chime_soft"
    ),
    CRISP_ALERT(
        id = "crisp_alert",
        label = "Crisp Alert",
        channelId = "ugvle_diag_chime_alert"
    ),
    SUBTLE_PULSE(
        id = "subtle_pulse",
        label = "Subtle Pulse",
        channelId = "ugvle_diag_chime_pulse"
    ),
    SYSTEM_DEFAULT(
        id = "system_default",
        label = "System Default",
        channelId = "ugvle_diag_system"
    ),
    SILENT(
        id = "silent",
        label = "Silent",
        channelId = "ugvle_diag_silent"
    );

    companion object {
        fun fromId(id: String?): NotificationSoundOption {
            return entries.firstOrNull { it.id == id } ?: SOFT_CHIME
        }
    }
}

interface NotificationPreferences {
    fun getSelectedSound(): NotificationSoundOption
    fun setSelectedSound(option: NotificationSoundOption)
    fun isAlertsEnabled(): Boolean
    fun setAlertsEnabled(enabled: Boolean)
}

class SharedPreferencesNotificationPreferences(context: Context) : NotificationPreferences {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun getSelectedSound(): NotificationSoundOption {
        return NotificationSoundOption.fromId(prefs.getString(KEY_SOUND_OPTION, null))
    }

    override fun setSelectedSound(option: NotificationSoundOption) {
        prefs.edit().putString(KEY_SOUND_OPTION, option.id).apply()
    }

    override fun isAlertsEnabled(): Boolean {
        return prefs.getBoolean(KEY_ALERTS_ENABLED, true)
    }

    override fun setAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ALERTS_ENABLED, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "ugvle_notification_prefs"
        private const val KEY_SOUND_OPTION = "selected_sound_option"
        private const val KEY_ALERTS_ENABLED = "diagnostic_alerts_enabled"
    }
}

class InMemoryNotificationPreferences(
    initialSound: NotificationSoundOption = NotificationSoundOption.SOFT_CHIME,
    initialEnabled: Boolean = true
) : NotificationPreferences {
    private var selected = initialSound
    private var enabled = initialEnabled

    override fun getSelectedSound(): NotificationSoundOption = selected
    override fun setSelectedSound(option: NotificationSoundOption) {
        selected = option
    }

    override fun isAlertsEnabled(): Boolean = enabled
    override fun setAlertsEnabled(enabled: Boolean) {
        this.enabled = enabled
    }
}

interface NotificationDispatcher {
    fun dispatch(title: String, message: String, option: NotificationSoundOption): Boolean
}

class AndroidNotificationDispatcher(context: Context) : NotificationDispatcher {
    private val appContext = context.applicationContext

    override fun dispatch(title: String, message: String, option: NotificationSoundOption): Boolean {
        return DiagnosticNotificationManager.showDiagnosticNotification(
            context = appContext,
            option = option,
            title = title,
            message = message
        )
    }
}

object NoOpNotificationDispatcher : NotificationDispatcher {
    override fun dispatch(title: String, message: String, option: NotificationSoundOption): Boolean = false
}

object DiagnosticNotificationManager {

    private const val NOTIFICATION_ID = 1001
    private var previewPlayer: MediaPlayer? = null

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun soundUriFor(context: Context, option: NotificationSoundOption): Uri? {
        val pkg = context.packageName
        return when (option) {
            NotificationSoundOption.SOFT_CHIME -> rawUri(pkg, R.raw.ugvle_chime_soft)
            NotificationSoundOption.CRISP_ALERT -> rawUri(pkg, R.raw.ugvle_chime_alert)
            NotificationSoundOption.SUBTLE_PULSE -> rawUri(pkg, R.raw.ugvle_chime_pulse)
            NotificationSoundOption.SYSTEM_DEFAULT ->
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            NotificationSoundOption.SILENT -> null
        }
    }

    private fun rawUri(packageName: String, rawResId: Int): Uri {
        return Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://$packageName/$rawResId")
    }

    fun ensureChannel(context: Context, option: NotificationSoundOption) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (manager.getNotificationChannel(option.channelId) != null) return

        val importance = if (option == NotificationSoundOption.SILENT) {
            NotificationManager.IMPORTANCE_LOW
        } else {
            NotificationManager.IMPORTANCE_DEFAULT
        }
        runCatching {
            val channel = NotificationChannel(
                option.channelId,
                "UGVLE Alerts (${option.label})",
                importance
            ).apply {
                description = "Diagnostic completion and UGVLE status alerts"
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                setSound(soundUriFor(context, option), audioAttrs)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun showDiagnosticNotification(
        context: Context,
        option: NotificationSoundOption,
        title: String,
        message: String
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        val appContext = context.applicationContext
        val compatManager = NotificationManagerCompat.from(appContext)
        if (!compatManager.areNotificationsEnabled()) return false
        ensureChannel(appContext, option)

        val builder = NotificationCompat.Builder(appContext, option.channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setPriority(
                if (option == NotificationSoundOption.SILENT) {
                    NotificationCompat.PRIORITY_LOW
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                }
            )

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            builder.setSound(soundUriFor(appContext, option))
        }

        return runCatching {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, builder.build())
            true
        }.getOrDefault(false)
    }

    @Synchronized
    fun previewSound(context: Context, option: NotificationSoundOption) {
        releasePreviewPlayer()
        val uri = soundUriFor(context.applicationContext, option) ?: return
        val appContext = context.applicationContext
        val player = MediaPlayer()
        previewPlayer = player
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            player.setDataSource(appContext, uri)
            player.setOnPreparedListener { mp ->
                if (previewPlayer === mp) {
                    runCatching { mp.start() }.onFailure { releaseIfSame(mp) }
                } else {
                    runCatching { mp.release() }
                }
            }
            player.setOnCompletionListener { mp ->
                releaseIfSame(mp)
            }
            player.setOnErrorListener { mp, _, _ ->
                releaseIfSame(mp)
                true
            }
            player.prepareAsync()
        } catch (_: Exception) {
            releaseIfSame(player)
        }
    }

    @Synchronized
    fun releasePreviewPlayer() {
        runCatching { previewPlayer?.release() }
        previewPlayer = null
    }

    @Synchronized
    private fun releaseIfSame(mp: MediaPlayer) {
        runCatching { mp.release() }
        if (previewPlayer === mp) {
            previewPlayer = null
        }
    }
}
