package com.jackmiller.storageid

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object MediaSessionState {
    var title by mutableStateOf("")
    var artist by mutableStateOf("")
    var isPlaying by mutableStateOf(false)
}

class MediaAccessService : NotificationListenerService() {
    private val controllers = mutableMapOf<MediaController, MediaController.Callback>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshSessions()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshSessions()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshSessions()
    }

    private fun refreshSessions() {
        runCatching {
            val manager = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
            val active: List<MediaController> =
                manager.getActiveSessions(ComponentName(this, MediaAccessService::class.java))

            controllers.keys.toList()
                .filter { old -> active.none { current -> current.sessionToken == old.sessionToken } }
                .forEach { old -> controllers.remove(old)?.let { callback -> old.unregisterCallback(callback) } }

            active.forEach { controller ->
                if (!controllers.containsKey(controller)) {
                    val callback = object : MediaController.Callback() {
                        override fun onMetadataChanged(metadata: MediaMetadata?) {
                            publish(controller)
                        }

                        override fun onPlaybackStateChanged(state: PlaybackState?) {
                            publish(controller)
                        }

                        override fun onSessionDestroyed() {
                            refreshSessions()
                        }
                    }
                    controllers[controller] = callback
                    controller.registerCallback(callback)
                }
            }

            val selected = active.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                ?: active.firstOrNull()
            if (selected == null) {
                MediaSessionState.title = ""
                MediaSessionState.artist = ""
                MediaSessionState.isPlaying = false
            } else {
                publish(selected)
            }
        }
    }

    private fun publish(controller: MediaController) {
        val metadata = controller.metadata
        MediaSessionState.title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        MediaSessionState.artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        MediaSessionState.isPlaying =
            controller.playbackState?.state == PlaybackState.STATE_PLAYING
    }

    override fun onListenerDisconnected() {
        controllers.forEach { (controller, callback) ->
            runCatching { controller.unregisterCallback(callback) }
        }
        controllers.clear()
        MediaSessionState.title = ""
        MediaSessionState.artist = ""
        MediaSessionState.isPlaying = false
        super.onListenerDisconnected()
    }
}
