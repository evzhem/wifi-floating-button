package com.wifi.floatingbutton

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * Главный экран приложения для управления плавающей кнопкой Wi-Fi.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var permissionHelper: PermissionHelper
    private lateinit var settingsManager: SettingsManager
    
    // UI элементы
    private lateinit var tvPermissionStatus: TextView
    private lateinit var btnGrantPermission: Button
    private lateinit var tvTimerLabel: TextView
    private lateinit var seekBarTimer: SeekBar
    private lateinit var tvTimerValue: TextView
    private lateinit var btnTimerMinus: Button
    private lateinit var btnTimerPlus: Button
    private lateinit var tvAndroid10Warning: TextView
    private lateinit var btnStart: Button
    private lateinit var btnStop: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        // Инициализация помощников
        permissionHelper = PermissionHelper(this)
        settingsManager = SettingsManager(this)
        
        // Инициализация UI элементов
        initViews()
        
        // Настройка обработчиков
        setupListeners()
        
        // Запрашиваем разрешение на уведомления если нужно (Android 13+)
        requestNotificationPermissionIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        // Обновляем статус разрешения при возврате в приложение
        updatePermissionStatus()
    }

    /**
     * Инициализирует UI элементы.
     */
    private fun initViews() {
        tvPermissionStatus = findViewById(R.id.tvPermissionStatus)
        btnGrantPermission = findViewById(R.id.btnGrantPermission)
        tvTimerLabel = findViewById(R.id.tvTimerLabel)
        seekBarTimer = findViewById(R.id.seekBarTimer)
        tvTimerValue = findViewById(R.id.tvTimerValue)
        btnTimerMinus = findViewById(R.id.btnTimerMinus)
        btnTimerPlus = findViewById(R.id.btnTimerPlus)
        tvAndroid10Warning = findViewById(R.id.tvAndroid10Warning)
        btnStart = findViewById(R.id.btnStart)
        btnStop = findViewById(R.id.btnStop)
        
        // Показываем предупреждение для Android 10+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tvAndroid10Warning.visibility = View.VISIBLE
        }
        
        // Загружаем сохранённое значение таймера
        val savedTimerSeconds = settingsManager.getTimerSeconds()
        updateTimerUI(savedTimerSeconds)
        
        // Обновляем статус разрешения
        updatePermissionStatus()
        
        // Обновляем состояние кнопок запуска/остановки
        updateServiceButtons()
    }

    /**
     * Настраивает обработчики событий.
     */
    private fun setupListeners() {
        // Кнопка выдачи разрешения
        btnGrantPermission.setOnClickListener {
            permissionHelper.requestOverlayPermission()
        }
        
        // SeekBar для выбора времени таймера
        seekBarTimer.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val seconds = progress.coerceIn(SettingsManager.MIN_TIMER_SECONDS, SettingsManager.MAX_TIMER_SECONDS)
                updateTimerUI(seconds)
                settingsManager.setTimerSeconds(seconds)
            }
            
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
        
        // Кнопка уменьшения времени
        btnTimerMinus.setOnClickListener {
            val currentSeconds = settingsManager.getTimerSeconds()
            val newSeconds = (currentSeconds - 1).coerceAtLeast(SettingsManager.MIN_TIMER_SECONDS)
            updateTimerUI(newSeconds)
            settingsManager.setTimerSeconds(newSeconds)
            seekBarTimer.progress = newSeconds
        }
        
        // Кнопка увеличения времени
        btnTimerPlus.setOnClickListener {
            val currentSeconds = settingsManager.getTimerSeconds()
            val newSeconds = (currentSeconds + 1).coerceAtMost(SettingsManager.MAX_TIMER_SECONDS)
            updateTimerUI(newSeconds)
            settingsManager.setTimerSeconds(newSeconds)
            seekBarTimer.progress = newSeconds
        }
        
        // Кнопка запуска сервиса
        btnStart.setOnClickListener {
            startFloatingButtonService()
        }
        
        // Кнопка остановки сервиса
        btnStop.setOnClickListener {
            stopFloatingButtonService()
        }
    }

    /**
     * Запрашивает разрешение на уведомления для Android 13+.
     */
    private fun requestNotificationPermissionIfNeeded() {
        if (permissionHelper.needsNotificationPermission()) {
            permissionHelper.requestNotificationPermission(this)
        }
    }

    /**
     * Обработка результата запроса разрешений.
     */
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        
        when (requestCode) {
            PermissionHelper.REQUEST_CODE_NOTIFICATION_PERMISSION -> {
                Toast.makeText(
                    this,
                    "Разрешение на уведомления: ${if (grantResults.isNotEmpty() && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) "выдано" else "отклонено"}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    /**
     * Обновляет отображение статуса разрешения.
     */
    private fun updatePermissionStatus() {
        val hasPermission = permissionHelper.hasOverlayPermission()
        
        tvPermissionStatus.text = getString(
            R.string.permission_status,
            if (hasPermission) getString(R.string.permission_granted) else getString(R.string.permission_not_granted)
        )
        
        btnGrantPermission.isEnabled = !hasPermission
        btnGrantPermission.text = if (hasPermission) {
            getString(R.string.btn_granted)
        } else {
            getString(R.string.btn_grant_permission)
        }
    }

    /**
     * Обновляет UI таймера.
     */
    private fun updateTimerUI(seconds: Int) {
        tvTimerValue.text = seconds.toString()
        tvTimerLabel.text = getString(R.string.timer_label, seconds)
    }

    /**
     * Обновляет состояние кнопок запуска и остановки.
     */
    private fun updateServiceButtons() {
        val isRunning = settingsManager.isServiceRunning()
        
        btnStart.isEnabled = !isRunning
        btnStop.isEnabled = isRunning
        
        if (isRunning) {
            btnStart.alpha = 0.5f
            btnStop.alpha = 1.0f
        } else {
            btnStart.alpha = 1.0f
            btnStop.alpha = 0.5f
        }
    }

    /**
     * Запускает сервис плавающей кнопки.
     */
    private fun startFloatingButtonService() {
        if (!permissionHelper.hasOverlayPermission()) {
            Toast.makeText(
                this,
                "Необходимо выдать разрешение на отображение поверх других приложений",
                Toast.LENGTH_LONG
            ).show()
            permissionHelper.requestOverlayPermission()
            return
        }
        
        if (permissionHelper.needsNotificationPermission()) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) 
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(
                    this,
                    "Необходимо выдать разрешение на уведомления",
                    Toast.LENGTH_LONG
                ).show()
                requestNotificationPermissionIfNeeded()
                return
            }
        }
        
        val intent = Intent(this, FloatingButtonService::class.java)
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        
        Toast.makeText(this, "Плавающая кнопка запущена", Toast.LENGTH_SHORT).show()
        updateServiceButtons()
    }

    /**
     * Останавливает сервис плавающей кнопки.
     */
    private fun stopFloatingButtonService() {
        val intent = Intent(this, FloatingButtonService::class.java)
        stopService(intent)
        
        Toast.makeText(this, "Плавающая кнопка остановлена", Toast.LENGTH_SHORT).show()
        updateServiceButtons()
    }
}
