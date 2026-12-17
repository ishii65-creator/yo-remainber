package com.ishii.geminiyo.service

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ishii.geminiyo.GeminiYoApp
import com.ishii.geminiyo.notification.NotificationHelper
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager backup poller so notifications still arrive even if the
 * foreground listener service is stopped by aggressive OEM battery optimizers.
 */
class NtfyPollWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? GeminiYoApp ?: return Result.success()
        val repo = app.userRepository
        val topicId = repo.getTopicIdOrNull() ?: return Result.success()
        val sinceTs = repo.getLastSeenTimestamp()

        val result = app.ntfyClient.pollMessages(topicId, sinceTs)
        result.onSuccess { messages ->
            messages.forEach { msg ->
                val isNew = repo.markMessageSeen(msg.id, msg.time)
                if (isNew) {
                    NotificationHelper.showYoNotification(
                        context = applicationContext,
                        senderName = msg.title,
                        message = msg.message,
                        messageId = msg.id
                    )
                }
            }
        }

        return if (result.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        private const val WORK_NAME = "gemini_yo_periodic_poll"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<NtfyPollWorker>(
                15, TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
