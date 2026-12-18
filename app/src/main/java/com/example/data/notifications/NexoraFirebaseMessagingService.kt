package com.example.data.notifications

import android.util.Log
import com.example.NovaIndiaApp
import com.example.data.repository.NexoraUpdateRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Receives Firebase Cloud Messaging token refreshes and app update push messages.
 *
 * Security notes:
 * - Declared `android:exported="false"` in AndroidManifest.xml.
 * - Never logs the raw FCM registration token.
 * - Never trusts download URLs from push payloads; tapping opens the App Update screen,
 *   which reads the verified active release from Cloud Firestore.
 */
class NexoraFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (token.isBlank() || Firebase.auth.currentUser == null) return
        val app = application as? NovaIndiaApp ?: return
        val repo = NexoraUpdateRepository(db = app.firestore)
        serviceScope.launch {
            repo.saveRefreshedFcmToken(applicationContext, token).onFailure {
                Log.w(TAG, "Deferred FCM token sync: ${it.javaClass.simpleName}")
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val isAppUpdate = data[NexoraNotificationHelper.FCM_DATA_TYPE_KEY] ==
            NexoraNotificationHelper.FCM_DATA_TYPE_APP_UPDATE
        val notif = remoteMessage.notification

        if (!isAppUpdate && notif == null) return

        val versionName = data["versionName"]?.trim().orEmpty()
        val updateType = data["updateType"]?.trim().orEmpty()
        val fallbackTitle = when {
            versionName.isNotEmpty() && updateType == "critical" ->
                "Critical Update: NEXORA v$versionName is available"
            versionName.isNotEmpty() && updateType == "important" ->
                "Important Update: NEXORA v$versionName is available"
            versionName.isNotEmpty() ->
                "NEXORA v$versionName is available"
            else -> "NEXORA update available"
        }
        val title = notif?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle
        val body = notif?.body?.takeIf { it.isNotBlank() }
            ?: "Tap to view release notes and download the latest official APK from GitHub."

        NexoraNotificationHelper.showAppUpdateNotification(
            context = applicationContext,
            title = title,
            body = body
        )
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "NexoraFcmService"
    }
}
