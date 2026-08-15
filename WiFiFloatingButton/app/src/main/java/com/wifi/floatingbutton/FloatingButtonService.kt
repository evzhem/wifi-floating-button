package com.wifi.floatingbutton

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.CountDownTimer
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Сервис для отображения плавающей кнопки управления Wi-Fi.
 * 
 * Особенности:
 * - Работает как Foreground Service
 * - Отображает кнопку поверх всех окон
 * - Поддерживает перетаскивание кнопки
 * - Обрабатывает короткие и длинные нажатия
 * - Показывает таймер при долгом нажатии
 */
class FloatingButtonService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var wifiHelper: WifiHelper
    private lateinit var settingsManager: SettingsManager
    
    private var floatingView: View? = null
    private var isServiceRunning = false
    private var countdownTimer: CountDownTimer? = null
    private var isTimerActive = false
    
    // Параметры для перетаскивания
    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f
    
    private val handler = Handler(Looper.getMainLooper())
    
    // Обновление состояния Wi-Fi
    private val wifiStatusChecker = object : Runnable {
        override fun run() {
            updateWifiButtonState()
            if (isServiceRunning) {
                handler.postDelayed(this, WIFI_STATUS_CHECK_INTERVAL)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        wifiHelper = WifiHelper(this)
        settingsManager = SettingsManager(this)
        
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        
        startForeground(NOTIFICATION_ID, createNotification())
        showFloatingButton()
        isServiceRunning = true
        settingsManager.setServiceRunning(true)
        
        // Запускаем периодическую проверку состояния Wi-Fi
        handler.post(wifiStatusChecker)
        
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        
        // Останавливаем таймер если активен
        countdownTimer?.cancel()
        
        // Останавливаем проверку статуса Wi-Fi
        handler.removeCallbacks(wifiStatusChecker)
        
        // Удаляем плавающую кнопку
        removeFloatingButton()
        
        isServiceRunning = false
        settingsManager.setServiceRunning(false)
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    /**
     * Создаёт канал уведомлений для Android 8+.
     */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Сервис плавающей кнопки Wi-Fi"
                setShowBadge(false)
            }
            
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    /**
     * Создаёт уведомление для Foreground Service.
     */
    private fun createNotification(): Notification {
        val stopIntent = Intent(this, FloatingButtonService::class.java).apply {
            action = ACTION_STOP_SERVICE
        }
        
        val stopPendingIntent = PendingIntent.getService(
            this,
            0,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Остановить", stopPendingIntent)
            .build()
    }

    /**
     * Отображает плавающую кнопку на экране.
     */
    private fun showFloatingButton() {
        if (floatingView != null) return
        
        // Inflate layout плавающей кнопки
        floatingView = LayoutInflater.from(this).inflate(R.layout.floating_button, null)
        
        val btnWifi = floatingView?.findViewById<ImageButton>(R.id.btnFloatingWifi)
        val tvCountdown = floatingView?.findViewById<TextView>(R.id.tvTimerCountdown)
        
        // Настраиваем параметры WindowManager
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            getWindowManagerType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = WindowManager.LayoutParams Gravity.TOP or WindowManager.LayoutParams Gravity.START
            
            // Восстанавливаем сохранённую позицию или используем значение по умолчанию
            x = settingsManager.getButtonPositionX()
            y = settingsManager.getButtonPositionY()
        }
        
        // Обработчик перетаскивания
        floatingView?.setOnTouchListener(object : View.OnTouchListener {
            private var isLongClick = false
            private val longClickHandler = Handler(Looper.getMainLooper())
            private val longClickRunnable = Runnable {
                isLongClick = true
                onLongClick()
            }
            
            override fun onTouch(view: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        isLongClick = false
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        
                        // Запускаем проверку на долгое нажатие
                        longClickHandler.postDelayed(longClickRunnable, LONG_PRESS_TIMEOUT.toLong())
                        
                        return true
                    }
                    
                    MotionEvent.ACTION_UP -> {
                        longClickHandler.removeCallbacks(longClickRunnable)
                        
                        if (!isLongClick && !isTimerActive) {
                            // Короткое нажатие - переключение Wi-Fi
                            onClick()
                        } else if (isTimerActive) {
                            // Таймер активен - отменяем его
                            cancelTimer()
                        }
                        
                        return true
                    }
                    
                    MotionEvent.ACTION_MOVE -> {
                        // Отменяем долгое нажатие если начали перетаскивание
                        val diffX = Math.abs(event.rawX - initialTouchX)
                        val diffY = Math.abs(event.rawY - initialTouchY)
                        
                        if (diffX > MOVE_THRESHOLD || diffY > MOVE_THRESHOLD) {
                            longClickHandler.removeCallbacks(longClickRunnable)
                            
                            // Перемещаем кнопку
                            params.x = initialX + (event.rawX - initialTouchX).toInt()
                            params.y = initialY + (event.rawY - initialTouchY).toInt()
                            windowManager.updateViewLayout(floatingView, params)
                        }
                        
                        return true
                    }
                }
                return false
            }
        })
        
        windowManager.addView(floatingView, params)
        
        // Обновляем состояние кнопки
        updateWifiButtonState()
    }

    /**
     * Получает тип окна в зависимости от версии Android.
     */
    private fun getWindowManagerType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    /**
     * Удаляет плавающую кнопку с экрана.
     */
    private fun removeFloatingButton() {
        floatingView?.let { view ->
            // Сохраняем позицию перед удалением
            val params = view.layoutParams as WindowManager.LayoutParams
            settingsManager.saveButtonPosition(params.x, params.y)
            
            try {
                windowManager.removeView(view)
            } catch (e: IllegalArgumentException) {
                // View уже удалён
            }
            floatingView = null
        }
    }

    /**
     * Обработчик короткого нажатия - переключение Wi-Fi.
     */
    private fun onClick() {
        val wasEnabled = wifiHelper.isWifiEnabled()
        wifiHelper.toggleWifi()
        
        // Небольшая задержка перед обновлением UI
        handler.postDelayed({
            updateWifiButtonState()
        }, 500)
    }

    /**
     * Обработчик долгого нажатия - запуск таймера.
     */
    private fun onLongClick() {
        if (isTimerActive) return
        
        val seconds = settingsManager.getTimerSeconds()
        startTimer(seconds)
    }

    /**
     * Запускает таймер выключения Wi-Fi.
     */
    private fun startTimer(seconds: Int) {
        isTimerActive = true
        
        val tvCountdown = floatingView?.findViewById<TextView>(R.id.tvTimerCountdown)
        val btnWifi = floatingView?.findViewById<ImageButton>(R.id.btnFloatingWifi)
        val bgDrawable = floatingView?.background?.mutate()
        
        // Выключаем Wi-Fi
        wifiHelper.disableWifi()
        
        // Показываем обратный отсчёт
        tvCountdown?.visibility = View.VISIBLE
        tvCountdown?.text = seconds.toString()
        
        // Меняем цвет кнопки на оранжевый (режим таймера)
        ContextCompat.getDrawable(this, R.drawable.floating_button_bg)?.let { drawable ->
            drawable.setTint(ContextCompat.getColor(this, R.color.wifi_timer_active))
            floatingView?.background = drawable
        }
        
        countdownTimer = object : CountDownTimer((seconds * 1000).toLong(), 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val remainingSeconds = (millisUntilFinished / 1000).toInt()
                tvCountdown?.text = remainingSeconds.toString()
            }
            
            override fun onFinish() {
                // Время вышло - включаем Wi-Fi обратно
                tvCountdown?.visibility = View.GONE
                isTimerActive = false
                
                // Возвращаем нормальный цвет кнопки
                updateWifiButtonState()
                
                // Включаем Wi-Fi
                wifiHelper.enableWifi()
                
                Toast.makeText(
                    this@FloatingButtonService,
                    "Wi-Fi включён",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }.start()
    }

    /**
     * Отменяет активный таймер.
     */
    private fun cancelTimer() {
        countdownTimer?.cancel()
        isTimerActive = false
        
        val tvCountdown = floatingView?.findViewById<TextView>(R.id.tvTimerCountdown)
        tvCountdown?.visibility = View.GONE
        
        // Включаем Wi-Fi сразу
        wifiHelper.enableWifi()
        
        // Обновляем состояние кнопки
        updateWifiButtonState()
        
        Toast.makeText(
            this,
            "Таймер отменён",
            Toast.LENGTH_SHORT
        ).show()
    }

    /**
     * Обновляет визуальное состояние кнопки в зависимости от статуса Wi-Fi.
     */
    private fun updateWifiButtonState() {
        val btnWifi = floatingView?.findViewById<ImageButton>(R.id.btnFloatingWifi)
        
        if (isTimerActive) {
            // Во время таймера не меняем цвет
            return
        }
        
        val isEnabled = wifiHelper.isWifiEnabled()
        
        // Меняем цвет фона кнопки
        ContextCompat.getDrawable(this, R.drawable.floating_button_bg)?.let { drawable ->
            drawable.setTint(
                ContextCompat.getColor(
                    this,
                    if (isEnabled) R.color.wifi_enabled else R.color.wifi_disabled
                )
            )
            floatingView?.background = drawable
        }
        
        // Меняем иконку Wi-Fi
        btnWifi?.setImageResource(
            if (isEnabled) {
                android.R.drawable.ic_wifi_signal_4
            } else {
                android.R.drawable.ic_dialog_alert
            }
        )
    }

    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val NOTIFICATION_CHANNEL_ID = "wifi_floating_button_channel"
        private const val ACTION_STOP_SERVICE = "com.wifi.floatingbutton.STOP_SERVICE"
        
        private const val LONG_PRESS_TIMEOUT = 500 // мс
        private const val MOVE_THRESHOLD = 10 // пикселей
        private const val WIFI_STATUS_CHECK_INTERVAL = 2000L // мс
    }
}
