package io.github.vimlinuz.kyro

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

// Android grants session discovery to enabled listeners. We never read notification content.
class MediaAccess : NotificationListenerService()

internal data class Media(
    val controller: MediaController,
    val metadata: MediaMetadata?,
    val playback: PlaybackState,
) {
    val playing get() = playback.state == PlaybackState.STATE_PLAYING
}

internal fun Context.mediaSessions() =
    callbackFlow<Media?> {
        val manager = requireNotNull(getSystemService(MediaSessionManager::class.java))
        val listener = ComponentName(this@mediaSessions, MediaAccess::class.java)
        val callbacks = mutableMapOf<MediaController, MediaController.Callback>()

        fun update() {
            val sessions =
                callbacks.keys.mapNotNull { controller ->
                    val state = controller.playbackState ?: return@mapNotNull null
                    if (state.state != PlaybackState.STATE_PLAYING && state.state != PlaybackState.STATE_PAUSED) return@mapNotNull null
                    Media(controller, controller.metadata, state)
                }
            trySend(sessions.firstOrNull { it.playing } ?: sessions.firstOrNull())
        }

        fun clear() {
            callbacks.forEach { (controller, callback) -> controller.unregisterCallback(callback) }
            callbacks.clear()
        }

        val changes =
            MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
                clear()
                controllers.orEmpty().forEach { controller ->
                    val callback =
                        object : MediaController.Callback() {
                            override fun onMetadataChanged(metadata: MediaMetadata?) = update()

                            override fun onPlaybackStateChanged(state: PlaybackState?) = update()

                            override fun onSessionDestroyed() {
                                callbacks.remove(controller)?.let { controller.unregisterCallback(it) }
                                update()
                            }
                        }
                    callbacks[controller] = callback
                    controller.registerCallback(callback)
                }
                update()
            }
        try {
            manager.addOnActiveSessionsChangedListener(changes, listener)
            changes.onActiveSessionsChanged(manager.getActiveSessions(listener))
        } catch (_: SecurityException) {
            trySend(null)
            close()
        }
        awaitClose {
            manager.removeOnActiveSessionsChangedListener(changes)
            clear()
        }
    }
