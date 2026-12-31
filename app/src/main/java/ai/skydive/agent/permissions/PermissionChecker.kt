package ai.skydive.agent.permissions

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat
import ai.skydive.agent.accessibility.SkydiveAccessibilityService
import ai.skydive.agent.service.SkydiveNotificationService

data class SkydivePermissionsState(
    val allFilesAndMedia: Boolean = false,
    val screenControl: Boolean = false,
    val floatingHelper: Boolean = false,
    val microphone: Boolean = false,
    val backgroundAlert: Boolean = false,
    val contacts: Boolean = false,
    val callPhone: Boolean = false,
    val writeSettings: Boolean = false,
    val dndPolicy: Boolean = false,
    val sendSms: Boolean = false,
    val notificationReader: Boolean = false,
    val batteryUnrestricted: Boolean = false
) {
    val canContinue: Boolean
        get() = if (!ai.skydive.agent.BuildConfig.ENABLE_SCREEN_CONTROL) {
            microphone
        } else {
            screenControl && floatingHelper && microphone
        }

    val coreReadyCount: Int
        get() = if (!ai.skydive.agent.BuildConfig.ENABLE_SCREEN_CONTROL) {
            if (microphone) 1 else 0
        } else {
            listOf(screenControl, floatingHelper, microphone).count { it }
        }

    val missingCoreLabels: List<String>
        get() = buildList {
            if (ai.skydive.agent.BuildConfig.ENABLE_SCREEN_CONTROL) {
                if (!screenControl) add("Screen Control")
                if (!floatingHelper) add("Floating Helper")
            }
            if (!microphone) add("Microphone")
        }
}

object PermissionChecker {

    fun checkAll(context: Context): SkydivePermissionsState = SkydivePermissionsState(
        allFilesAndMedia = ai.skydive.agent.BuildConfig.ENABLE_SCREEN_CONTROL && hasAllFilesOrMedia(context),
        screenControl = ai.skydive.agent.BuildConfig.ENABLE_SCREEN_CONTROL && isAccessibilityEnabled(context),
        floatingHelper = ai.skydive.agent.BuildConfig.ENABLE_SCREEN_CONTROL && Settings.canDrawOverlays(context),
        microphone = hasPermission(context, Manifest.permission.RECORD_AUDIO),
        backgroundAlert = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        },
        contacts = ai.skydive.agent.BuildConfig.ENABLE_SCREEN_CONTROL && hasPermission(context, Manifest.permission.READ_CONTACTS),
        callPhone = ai.skydive.agent.BuildConfig.ENABLE_SCREEN_CONTROL && hasPermission(context, Manifest.permission.CALL_PHONE),
        writeSettings = ai.skydive.agent.BuildConfig.ENABLE_SCREEN_CONTROL && Settings.System.canWrite(context),
        dndPolicy = ai.skydive.agent.BuildConfig.ENABLE_SCREEN_CONTROL && isDndPolicyGranted(context),
        sendSms = ai.skydive.agent.BuildConfig.ENABLE_SCREEN_CONTROL && hasPermission(context, Manifest.permission.SEND_SMS),
        notificationReader = ai.skydive.agent.BuildConfig.ENABLE_SCREEN_CONTROL && SkydiveNotificationService.isEnabled(context),
        batteryUnrestricted = isIgnoringBatteryOptimizations(context)
    )

    fun hasAllFilesOrMedia(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()) {
            return true
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(context, Manifest.permission.READ_MEDIA_VIDEO) ||
                hasPermission(context, Manifest.permission.READ_MEDIA_IMAGES) ||
                hasPermission(context, Manifest.permission.READ_MEDIA_AUDIO) ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    hasPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED))
        } else {
            hasPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        if (SkydiveAccessibilityService.instance != null) return true
        val cn = ComponentName(context, SkydiveAccessibilityService::class.java)
        val expectedFull = cn.flattenToString()
        val expectedShort = cn.flattenToShortString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabled.split(':').any { raw ->
            val entry = raw.trim()
            entry.equals(expectedFull, ignoreCase = true) ||
                entry.equals(expectedShort, ignoreCase = true) ||
                (entry.startsWith("${context.packageName}/", ignoreCase = true) &&
                    entry.endsWith("SkydiveAccessibilityService", ignoreCase = true))
        }
    }

    fun isDndPolicyGranted(context: Context): Boolean = runCatching {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.isNotificationPolicyAccessGranted == true
    }.getOrDefault(false)

    fun hasPermission(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun openAllFilesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }.onFailure {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        }
    }

    fun openAccessibilitySettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openOverlaySettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openWriteSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openDndSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openNotificationReaderSettings(context: Context) {
        SkydiveNotificationService.openSettings(context)
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean = runCatching {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    }.getOrDefault(false)

    fun openBatteryOptimizationSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun openAppInfoSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
