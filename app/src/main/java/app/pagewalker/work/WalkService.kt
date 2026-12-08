package app.pagewalker.work

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import app.pagewalker.MainActivity
import app.pagewalker.R
import app.pagewalker.app
import app.pagewalker.domain.distU
import app.pagewalker.domain.leftU
import app.pagewalker.domain.tr
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

/**
 * Keeps counting while the app is out of sight. Android hands live step counts only to an app on screen or one
 * running a foreground service, and some phones (Xiaomi above all) freeze the quarter-hourly work for hours;
 * so while hidden the app becomes one, with a quiet note that shows the day's steps and the way to the next page.
 * It stops as soon as the app is open again.
 */
class WalkService : Service() {
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val ok = runCatching {
            ServiceCompat.startForeground(this, ID, note(), ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH)
        }.onFailure { Log.w(TAG, "startForeground", it) }.isSuccess
        if (!ok) { stopSelf(); return START_NOT_STICKY }
        if (intent?.action == STOP) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        val a = app
        if (job == null && a.sensor.allowed) {
            job = a.scope.launch {
                var shownAt = 0L
                a.sensor.live().conflate().collect { v ->
                    a.reading(v)
                    val now = System.currentTimeMillis()
                    if (now - shownAt > 20_000) {
                        shownAt = now
                        // a still note is left alone, so it doesn't pop up in the shade with every update (#6)
                        if (a.store.now().settings.liveNote) runCatching { getSystemService(NotificationManager::class.java).notify(ID, note()) }
                        runCatching { Notes.check(applicationContext) }
                    }
                    delay(3000)
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        job?.cancel()
        super.onDestroy()
    }

    private fun note(): Notification {
        val m = getSystemService(NotificationManager::class.java)
        if (m.getNotificationChannel(CHANNEL) == null) {
            m.createNotificationChannel(NotificationChannel(CHANNEL, tr("Счёт шагов", "Counting steps"), NotificationManager.IMPORTANCE_LOW))
        }
        val a = app
        val w = a.store.now()
        if (!w.settings.liveNote) {
            // the least a counting service may show: one line in a channel Android keeps folded at the bottom
            if (m.getNotificationChannel(QUIET) == null) {
                m.createNotificationChannel(NotificationChannel(QUIET, tr("Счёт шагов без расстояния", "Counting steps, no distance"), NotificationManager.IMPORTANCE_MIN))
            }
            return NotificationCompat.Builder(this, QUIET)
                .setSmallIcon(R.drawable.ic_note)
                .setContentTitle(tr("Шаги считаются", "Counting steps"))
                .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .build()
        }
        val snap = a.snapshot()
        val st = snap.of(w.inHand?.id)
        val title = tr("Сегодня ${distU(snap.todayKm)}", "Today ${distU(snap.todayKm)}")
        val text = when {
            st == null -> tr("Маршрут не выбран: шаги идут в общий счёт.", "No route in hand: steps go to your total.")
            st.finished -> tr("Маршрут «${st.route.title.text}» пройден.", "“${st.route.title.text}” is walked.")
            else -> tr("До этапа «${st.route.stages[st.next!!].title.text}» ${leftU(st.toNext)}", "${leftU(st.toNext)} to “${st.route.stages[st.next!!].title.text}”")
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_note)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    companion object {
        private const val TAG = "WalkService"
        private const val CHANNEL = "walk"
        private const val QUIET = "walk_quiet"
        private const val ID = 10
        private const val STOP = "stop"

        @Volatile private var started = false

        /** Called as the app goes out of sight, while it still may start a foreground service. */
        fun start(context: Context) {
            val a = context.app
            if (!a.sensor.allowed || !a.store.now().settings.background || a.store.now().start < 0) return
            runCatching { context.startForegroundService(Intent(context, WalkService::class.java)) }
                .onSuccess { started = true }
                .onFailure { Log.w(TAG, "start", it) }
        }

        /** Called as the app comes back; asked to stop, it does so after reaching startForeground. */
        fun stop(context: Context) {
            if (!started) return
            started = false
            runCatching { context.startService(Intent(context, WalkService::class.java).setAction(STOP)) }
                .onFailure { Log.w(TAG, "stop", it); context.stopService(Intent(context, WalkService::class.java)) }
        }
    }
}
