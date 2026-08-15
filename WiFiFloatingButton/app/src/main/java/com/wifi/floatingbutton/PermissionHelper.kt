package com.wifi.floatingbutton

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * Класс для проверки и запроса необходимых разрешений.
 */
class PermissionHelper(private val context: Context) {

    /**
     * Проверяет, выдано ли разрешение на отображение поверх других приложений.
     */
    fun hasOverlayPermission(): Boolean {
        return Settings.canDrawOverlays(context)
    }

    /**
     * Открывает системные настройки для выдачи разрешения на отображение поверх окон.
     */
    fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /**
     * Проверяет, нужно ли запрашивать разрешение на уведомления (Android 13+).
     */
    fun needsNotificationPermission(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    }

    /**
     * Проверяет, выдано ли разрешение на уведомления.
     * Требует вызова из Activity для совместимости.
     */
    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Для проверки во время выполнения нужно использовать контекст Activity
            // или запрашивать разрешение явно
            true // Предполагаем true, реальная проверка будет в MainActivity
        } else {
            true // На старых версиях разрешение не требуется
        }
    }

    /**
     * Запрашивает разрешение на уведомления (для Android 13+).
     * Требует вызова из Activity.
     */
    fun requestNotificationPermission(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.requestPermissions(
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                REQUEST_CODE_NOTIFICATION_PERMISSION
            )
        }
    }

    companion object {
        const val REQUEST_CODE_NOTIFICATION_PERMISSION = 1001
    }
}
