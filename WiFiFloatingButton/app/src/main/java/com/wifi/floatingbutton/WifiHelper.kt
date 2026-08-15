package com.wifi.floatingbutton

import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.widget.Toast

/**
 * Класс для управления Wi-Fi.
 * 
 * Важное замечание: Начиная с Android 10 (API 29), приложения не могут напрямую
 * включать/выключать Wi-Fi через WifiManager.setWifiEnabled(). Это ограничение системы.
 * 
 * Для Android 10+ используется fallback - открытие панели настроек Wi-Fi.
 */
class WifiHelper(private val context: Context) {

    private val wifiManager: WifiManager? by lazy {
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    }

    /**
     * Проверяет, включен ли Wi-Fi в данный момент.
     */
    fun isWifiEnabled(): Boolean {
        return try {
            wifiManager?.isWifiEnabled ?: false
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException при проверке состояния Wi-Fi", e)
            false
        }
    }

    /**
     * Переключает состояние Wi-Fi (вкл/выкл).
     * 
     * @return true если переключение выполнено напрямую, false если использован fallback
     */
    fun toggleWifi(): Boolean {
        val isEnabled = isWifiEnabled()
        return if (isEnabled) {
            disableWifi()
        } else {
            enableWifi()
        }
    }

    /**
     * Включает Wi-Fi.
     * 
     * @return true если включение выполнено напрямую, false если использован fallback
     */
    fun enableWifi(): Boolean {
        return setWifiEnabled(true)
    }

    /**
     * Выключает Wi-Fi.
     * 
     * @return true если выключение выполнено напрямую, false если использован fallback
     */
    fun disableWifi(): Boolean {
        return setWifiEnabled(false)
    }

    /**
     * Устанавливает состояние Wi-Fi.
     * 
     * @param enabled true для включения, false для выключения
     * @return true если операция выполнена напрямую, false если использован fallback
     */
    private fun setWifiEnabled(enabled: Boolean): Boolean {
        return if (canDirectlyToggleWifi()) {
            // На старых версиях Android можно управлять напрямую
            try {
                wifiManager?.setWifiEnabled(enabled)
                Log.d(TAG, "Wi-Fi ${if (enabled) "включен" else "выключен"} напрямую")
                true
            } catch (e: SecurityException) {
                Log.e(TAG, "SecurityException при прямом управлении Wi-Fi", e)
                openWifiPanel()
                false
            } catch (e: Exception) {
                Log.e(TAG, "Ошибка при прямом управлении Wi-Fi", e)
                openWifiPanel()
                false
            }
        } else {
            // На Android 10+ открываем панель настроек
            Log.d(TAG, "Прямое управление Wi-Fi недоступно, открываем панель настроек")
            openWifiPanel()
            false
        }
    }

    /**
     * Проверяет, можно ли напрямую управлять Wi-Fi.
     * На Android 10+ (API 29+) это невозможно для обычных приложений.
     */
    private fun canDirectlyToggleWifi(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
    }

    /**
     * Открывает системную панель Wi-Fi.
     * На Android 10+ это единственный способ изменить настройки Wi-Fi.
     */
    private fun openWifiPanel() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Android 10+: используем Panel API
                val intent = Intent(Settings.Panel.ACTION_WIFI)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                Toast.makeText(
                    context,
                    "Откройте панель Wi-Fi для изменения настроек",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                // Более старые версии: открываем настройки Wi-Fi
                val intent = Intent(Settings.ACTION_WIFI_SETTINGS)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка при открытии панели Wi-Fi", e)
            Toast.makeText(
                context,
                "Не удалось открыть настройки Wi-Fi",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    companion object {
        private const val TAG = "WifiHelper"
    }
}
