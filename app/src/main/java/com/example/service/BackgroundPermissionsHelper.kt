package com.example.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

data class BackgroundStatus(
    val isIgnoringBatteryOptimizations: Boolean,
    val hasNotificationPermission: Boolean,
    val hasWakeLockPermission: Boolean,
    val hasForegroundServicePermission: Boolean,
) {
    val needsAttention: Boolean
        get() = !isIgnoringBatteryOptimizations || !hasNotificationPermission
}

object BackgroundPermissionsHelper {

    fun checkStatus(context: Context): BackgroundStatus {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val ignoringBattery = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false

        val hasNotification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val hasWakeLock = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WAKE_LOCK,
        ) == PackageManager.PERMISSION_GRANTED

        val hasFgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.FOREGROUND_SERVICE,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        return BackgroundStatus(
            isIgnoringBatteryOptimizations = ignoringBattery,
            hasNotificationPermission = hasNotification,
            hasWakeLockPermission = hasWakeLock,
            hasForegroundServicePermission = hasFgs,
        )
    }

    fun requestIgnoreBatteryOptimizations(context: Context) {
        val directIntent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedDirect = runCatching {
            context.startActivity(directIntent)
        }.isSuccess

        if (!launchedDirect) {
            val fallbackIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallbackIntent) }
        }
    }
}
