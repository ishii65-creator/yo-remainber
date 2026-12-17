package com.ishii.geminiyo.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.ishii.geminiyo.GeminiYoApp
import com.ishii.geminiyo.network.NtfyClient
import com.ishii.geminiyo.notification.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Call
import java.io.IOException

class NtfyListenerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var listenJob: Job? = null
    @Volatile
    private var activeCall: Call? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundSafe()
        registerNetworkCallback()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundSafe()
        if (listenJob?.isActive != true) {
            startListening()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        unregisterNetworkCallback()
        activeCall?.cancel()
        listenJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundSafe() {
        val notification = NotificationHelper.buildForegroundNotification(this)
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(
                this,
                NotificationHelper.FOREGROUND_NOTIFICATION_ID,
                notification,
                serviceType
            )
        }.onFailure { e ->
            Log.w(TAG, "Failed to enter foreground", e)
        }
    }

    private fun startListening() {
        val app = application as GeminiYoApp
        val repo = app.userRepository
        val ntfyClient = app.ntfyClient

        listenJob = serviceScope.launch {
            var backoffMs = INITIAL_BACKOFF_MS
            while (isActive) {
                val topicId = runCatching { repo.ensureTopicId() }.getOrNull()
                if (topicId.isNullOrBlank()) {
                    delay(5_000L)
                    continue
                }

                val sinceTs = runCatching { repo.getLastSeenTimestamp() }.getOrNull()
                val call = ntfyClient.createStreamCall(topicId, sinceTs)
                activeCall = call

                try {
                    call.execute().use { response ->
                        if (!response.isSuccessful) {
                            throw IOException("Stream HTTP ${response.code}")
                        }
                        // Connected successfully -> reset backoff
                        backoffMs = INITIAL_BACKOFF_MS
                        val reader = response.body?.charStream()?.buffered() ?: return@use
                        while (isActive) {
                            val line = reader.readLine() ?: break
                            val message = NtfyClient.parseMessageLine(line) ?: continue
                            val isNew = repo.markMessageSeen(message.id, message.time)
                            if (isNew) {
                                NotificationHelper.showYoNotification(
                                    context = applicationContext,
                                    senderName = message.title,
                                    message = message.message,
                                    messageId = message.id
                                )
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (isActive) {
                        Log.d(TAG, "Stream interrupted, reconnecting in ${backoffMs}ms: ${e.message}")
                    }
                } finally {
                    if (activeCall === call) {
                        activeCall = null
                    }
                }

                if (isActive) {
                    delay(backoffMs)
                    backoffMs = (backoffMs * 2).coerceAtMost(MAX_BACKOFF_MS)
                }
            }
        }
    }

    private fun registerNetworkCallback() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                // If the stream is stuck on an old socket, cancel it to force quick reconnect
                if (listenJob?.isActive != true) {
                    startListening()
                }
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching {
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
        }
    }

    private fun unregisterNetworkCallback() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        networkCallback?.let { cb ->
            runCatching { cm.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
    }

    companion object {
        private const val TAG = "NtfyListenerService"
        private const val INITIAL_BACKOFF_MS = 2_000L
        private const val MAX_BACKOFF_MS = 30_000L

        fun start(context: Context) {
            val intent = Intent(context, NtfyListenerService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure { e ->
                // On Android 12+, background starts may be restricted; WorkManager remains active as fallback.
                Log.w(TAG, "Unable to start foreground service now: ${e.message}")
            }
        }
    }
}
