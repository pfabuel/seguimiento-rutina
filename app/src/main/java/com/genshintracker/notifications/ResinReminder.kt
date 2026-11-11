package com.genshintracker.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.genshintracker.MainActivity
import com.genshintracker.R
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

object ResinReminder {
    private const val CHANNEL_ID = "resin"
    private const val WORK_NAME = "resin_full"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "Resina llena", NotificationManager.IMPORTANCE_DEFAULT)
            ch.description = "Aviso cuando la resina original estimada llega al máximo"
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    /** Programa el aviso para [fullAt]; si es null o ya pasó, lo cancela. */
    fun schedule(context: Context, fullAt: Instant?) {
        val wm = WorkManager.getInstance(context)
        if (fullAt == null || fullAt.isBefore(Instant.now())) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val delay = Duration.between(Instant.now(), fullAt).toMillis()
        val req = OneTimeWorkRequestBuilder<ResinWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        wm.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, req)
    }

    fun cancel(context: Context) = WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)

    fun show(context: Context) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val intent = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("¡Resina llena!")
            .setContentText("Tu resina original estimada ha llegado al máximo.")
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(1, n)
    }
}

class ResinWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        ResinReminder.show(applicationContext)
        return Result.success()
    }
}
