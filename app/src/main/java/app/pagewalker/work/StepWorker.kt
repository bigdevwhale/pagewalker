package app.pagewalker.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.pagewalker.app
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/** Every quarter of an hour, even with the app closed: both step sources into the days, then a word if a new page opened. */
class StepWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        runCatching { applicationContext.app.sync() }
        runCatching { Notes.check(applicationContext) }
        return Result.success()
    }

    companion object {
        fun schedule(c: Context) = WorkManager.getInstance(c).enqueueUniquePeriodicWork("steps", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<StepWorker>(15, TimeUnit.MINUTES).build())
    }
}

/**
 * The counter starts again from zero after a reboot, and what was walked since the last reading would be lost.
 * So the phone going down is a moment for one last quick reading; and starting up, for scheduling the work again.
 */
class Power : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.app
        when (intent.action) {
            Intent.ACTION_SHUTDOWN, "android.intent.action.REBOOT" -> {
                val done = goAsync()
                app.scope.launch {
                    withTimeoutOrNull(2_500) { app.sensor.read(2_000)?.let { app.reading(it) } }
                    done.finish()
                }
            }
            else -> StepWorker.schedule(context)
        }
    }
}
