package app.larder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** Keeps a job going while Larder is in the background, with its progress in a notification. */
class JobService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val jobs get() = (application as LarderApp).jobs

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == CANCEL) jobs.cancel()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "File progress", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, note(jobs.state.value), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        scope.coroutineContext[kotlinx.coroutines.Job]!!.let { parent -> parent.children.forEach { it.cancel() } }
        scope.launch {
            jobs.state.onEach { s ->
                if (s == null || s.finished) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(startId) } else { nm.notify(1, note(s)); delay(400) }
            }.collect()
        }
        return START_NOT_STICKY
    }

    private fun note(s: JobState?): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, JobService::class.java).setAction(CANCEL), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_launcher_foreground).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .setContentTitle(if (s == null) "Working" else "${s.doing} ${minOf(s.done + 1, s.total)} of ${s.total}").setContentText(s?.name)
            .setProgress(1000, ((s?.fraction ?: 0f) * 1000).toInt(), s == null)
            .addAction(Notification.Action.Builder(null, "Cancel", stop).build()).build()
    }

    /** Android 15 allows this kind of work six hours a day. */
    override fun onTimeout(startId: Int, fgsType: Int) { jobs.cancel(); stopSelf() }

    override fun onDestroy() = scope.cancel()

    private companion object { const val CHANNEL = "jobs"; const val CANCEL = "cancel" }
}
