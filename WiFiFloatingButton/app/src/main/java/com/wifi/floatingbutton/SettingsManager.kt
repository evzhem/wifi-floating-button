package com.wifi.floatingbutton

import android.content.Context
import android.content.SharedPreferences

/**
 * Класс для работы с настройками приложения.
 * Использует SharedPreferences для хранения:
 * - выбранного времени таймера (1-10 секунд)
 * - позиции плавающей кнопки
 * - статуса запуска сервиса
 */
class SettingsManager(private val context: Context) {

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * Получает выбранное время таймера в секундах (1-10).
     */
    fun getTimerSeconds(): Int {
        return prefs.getInt(KEY_TIMER_SECONDS, DEFAULT_TIMER_SECONDS)
    }

    /**
     * Сохраняет выбранное время таймера.
     */
    fun setTimerSeconds(seconds: Int) {
        val clampedSeconds = seconds.coerceIn(MIN_TIMER_SECONDS, MAX_TIMER_SECONDS)
        prefs.edit().putInt(KEY_TIMER_SECONDS, clampedSeconds).apply()
    }

    /**
     * Проверяет, запущен ли сервис плавающей кнопки.
     */
    fun isServiceRunning(): Boolean {
        return prefs.getBoolean(KEY_SERVICE_RUNNING, false)
    }

    /**
     * Устанавливает статус запуска сервиса.
     */
    fun setServiceRunning(running: Boolean) {
        prefs.edit().putBoolean(KEY_SERVICE_RUNNING, running).apply()
    }

    /**
     * Получает сохранённую позицию X для плавающей кнопки.
     */
    fun getButtonPositionX(): Int {
        return prefs.getInt(KEY_BUTTON_POSITION_X, DEFAULT_POSITION_X)
    }

    /**
     * Получает сохранённую позицию Y для плавающей кнопки.
     */
    fun getButtonPositionY(): Int {
        return prefs.getInt(KEY_BUTTON_POSITION_Y, DEFAULT_POSITION_Y)
    }

    /**
     * Сохраняет позицию плавающей кнопки.
     */
    fun saveButtonPosition(x: Int, y: Int) {
        prefs.edit()
            .putInt(KEY_BUTTON_POSITION_X, x)
            .putInt(KEY_BUTTON_POSITION_Y, y)
            .apply()
    }

    /**
     * Сбрасывает позицию кнопки к значению по умолчанию.
     */
    fun resetButtonPosition() {
        prefs.edit()
            .remove(KEY_BUTTON_POSITION_X)
            .remove(KEY_BUTTON_POSITION_Y)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "wifi_floating_button_prefs"
        
        private const val KEY_TIMER_SECONDS = "timer_seconds"
        private const val KEY_SERVICE_RUNNING = "service_running"
        private const val KEY_BUTTON_POSITION_X = "button_position_x"
        private const val KEY_BUTTON_POSITION_Y = "button_position_y"
        
        const val MIN_TIMER_SECONDS = 1
        const val MAX_TIMER_SECONDS = 10
        const val DEFAULT_TIMER_SECONDS = 5
        const val DEFAULT_POSITION_X = 100
        const val DEFAULT_POSITION_Y = 100
    }
}
