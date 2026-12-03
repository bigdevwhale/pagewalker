package app.pagewalker.work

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
import app.pagewalker.MainActivity
import app.pagewalker.R
import app.pagewalker.app
import app.pagewalker.domain.RunState
import app.pagewalker.domain.distU
import app.pagewalker.domain.tr

/** One note when the route in hand reaches a new stage or its end; never a reminder to walk. */
object Notes {
    private const val CHANNEL = "stages"

    fun allowed(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun check(context: Context) {
        val a = context.app
        val w = a.store.now()
        val run = w.inHand ?: return
        val s = a.snapshot().of(run.id) ?: return
        val told = maxOf(w.told[run.id] ?: 0, w.opened[run.id] ?: 1)
        if (s.reached <= told) return
        a.store.told(run.id, s.reached)
        if (!w.settings.notify || !allowed(context)) return
        val (title, text) = words(s)
        show(context, title, text)
    }

    fun words(s: RunState): Pair<String, String> {
        val r = s.route
        return if (s.finished) {
            tr("Маршрут пройден: ", "Route walked: ") + r.title.text to
                tr("Все ${distU(s.total)} позади. Книга встанет на полку.", "All ${distU(s.total)} behind you. The book goes on the shelf.")
        } else {
            val st = r.stages[s.current]
            tr("Новый этап: ", "New stage: ") + st.title.text to
                (st.text.text.takeIf { it.isNotBlank() }?.let { if (it.length > 140) it.take(140).substringBeforeLast(' ') + "…" else it }
                    ?: tr("«${r.title.text}», этап ${s.current} из ${r.stages.size - 1}.", "“${r.title.text}”, stage ${s.current} of ${r.stages.size - 1}."))
        }
    }

    private fun show(context: Context, title: String, text: String) {
        val m = context.getSystemService(NotificationManager::class.java)
        if (m.getNotificationChannel(CHANNEL) == null) {
            m.createNotificationChannel(NotificationChannel(CHANNEL, tr("Новые этапы", "New stages"), NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(context, 1, Intent(context, MainActivity::class.java).putExtra("open", "path").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_note)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        @Suppress("MissingPermission")
        NotificationManagerCompat.from(context).notify(2, n)
    }
}
