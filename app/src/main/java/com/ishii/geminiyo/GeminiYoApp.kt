package com.ishii.geminiyo

import android.app.Application
import com.ishii.geminiyo.data.UserRepository
import com.ishii.geminiyo.network.NtfyClient
import com.ishii.geminiyo.notification.NotificationHelper
import com.ishii.geminiyo.service.NtfyPollWorker

class GeminiYoApp : Application() {

    lateinit var userRepository: UserRepository
        private set

    lateinit var ntfyClient: NtfyClient
        private set

    override fun onCreate() {
        super.onCreate()
        userRepository = UserRepository(applicationContext)
        ntfyClient = NtfyClient()
        NotificationHelper.ensureChannels(this)
        NtfyPollWorker.schedule(this)
    }
}
