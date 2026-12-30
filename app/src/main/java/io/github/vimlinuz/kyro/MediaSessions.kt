package io.github.vimlinuz.kyro

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

internal data class Media(
    val controller: MediaController,
    val metadata: MediaMetadata?,
    val playback: PlaybackState,
) {
    val playing get() = playback.state == PlaybackState.STATE_PLAYING
}

internal fun Context.mediaSessions() =
    callbackFlow<List<Media>> {
        val manager = requireNotNull(getSystemService(MediaSessionManager::class.java))
        val listener = ComponentName(this@mediaSessions, MediaAccess::class.java)
        val callbacks = mutableMapOf<MediaController, MediaController.Callback>()

        fun update() {
            val sessions =
                callbacks.keys.mapNotNull { controller ->
                    val state = runCatching { controller.playbackState }.getOrNull() ?: return@mapNotNull null
                    if (state.state != PlaybackState.STATE_PLAYING && state.state != PlaybackState.STATE_PAUSED) return@mapNotNull null
                    Media(controller, runCatching { controller.metadata }.getOrNull(), state)
                }
            trySend(sessions)
        }

        fun unregister(block: () -> Unit) {
            try {
                block()
            } catch (_: RuntimeException) {
                // A dead media service has already dropped the callback.
            }
        }

        fun clear() {
            callbacks.forEach { (controller, callback) -> unregister { controller.unregisterCallback(callback) } }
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
                                callbacks.remove(controller)?.let { unregister { controller.unregisterCallback(it) } }
                                update()
                            }
                        }
                    if (runCatching { controller.registerCallback(callback) }.isSuccess) callbacks[controller] = callback
                }
                update()
            }
        try {
            manager.addOnActiveSessionsChangedListener(changes, listener)
            changes.onActiveSessionsChanged(manager.getActiveSessions(listener))
        } catch (_: RuntimeException) {
            trySend(emptyList())
            close()
        }
        awaitClose {
            unregister { manager.removeOnActiveSessionsChangedListener(changes) }
            clear()
        }
    }
