package com.chifahi.mespas

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import java.time.LocalDate

/**
 * Service qui tourne tout le temps (jour et nuit) et lit le capteur de pas du téléphone.
 * Le capteur compte même quand l'écran est éteint ; le service récupère les pas en retard.
 */
class StepService : Service(), SensorEventListener {

    private lateinit var store: StepStore
    private var sensorManager: SensorManager? = null

    override fun onCreate() {
        super.onCreate()
        store = StepStore(this)
        createChannel(this)
        val notif = buildNotification(this, store.total(LocalDate.now()), store.goal)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH)
        } else {
            startForeground(NOTIF_ID, notif)
        }
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (sensor != null) {
            // Les pas sont envoyés par paquets (au plus toutes les 30 s) pour économiser la batterie.
            sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL, 30_000_000)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_STEP_COUNTER) return
        store.onSensor(event.values[0])
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIF_ID, buildNotification(this, store.total(LocalDate.now()), store.goal))
        sendBroadcast(Intent(ACTION_UPDATE).setPackage(packageName))
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onDestroy() {
        sensorManager?.unregisterListener(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL = "pas"
        const val NOTIF_ID = 1
        const val ACTION_UPDATE = "com.chifahi.mespas.UPDATE"

        fun start(context: Context) {
            val i = Intent(context, StepService::class.java)
            try {
                context.startForegroundService(i)
            } catch (_: Exception) {
                // Permission pas encore donnée : l'appli réessaiera à l'ouverture.
            }
        }

        fun createChannel(context: Context) {
            val ch = NotificationChannel(CHANNEL, "Compteur de pas", NotificationManager.IMPORTANCE_LOW)
            ch.setShowBadge(false)
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }

        fun buildNotification(context: Context, steps: Int, goal: Int): Notification {
            val pi = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val pct = if (goal > 0) (steps * 100 / goal) else 0
            return Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle("$steps pas aujourd'hui")
                .setContentText("Objectif : $goal pas ($pct %)")
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pi)
                .setProgress(goal, minOf(steps, goal), false)
                .build()
        }
    }
}
