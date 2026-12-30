package io.github.vimlinuz.kyro

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

internal data class Media(
    val controller: MediaController,
    val metadata: MediaMetadata?,
    val playback: PlaybackState,
    val transitioning: Boolean = false,
) {
    val playing get() = playback.state == PlaybackState.STATE_PLAYING
}

internal fun Context.mediaSessions() =
    callbackFlow<List<Media>> {
        val manager = requireNotNull(getSystemService(MediaSessionManager::class.java))
        val listener = ComponentName(this@mediaSessions, MediaAccess::class.java)
        val callbacks = mutableMapOf<MediaController, MediaController.Callback>()

        val current = mutableMapOf<MediaSession.Token, Media>()

        fun publish() {
            trySend(callbacks.keys.mapNotNull { current[it.sessionToken] })
        }

        fun update(
            controller: MediaController,
            state: PlaybackState?,
            metadata: MediaMetadata?,
        ) {
            val token = controller.sessionToken
            val previous = current[token]
            when (state?.state) {
                PlaybackState.STATE_PLAYING, PlaybackState.STATE_PAUSED -> {
                    current[token] = Media(controller, metadata, state)
                }

                // Keep an existing player mounted while it changes tracks. Don't promote idle sessions.
                PlaybackState.STATE_BUFFERING, PlaybackState.STATE_SKIPPING_TO_NEXT,
                PlaybackState.STATE_SKIPPING_TO_PREVIOUS, PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM,
                -> {
                    if (previous == null) return
                    current[token] = previous.copy(controller = controller, metadata = metadata ?: previous.metadata, transitioning = true)
                }

                else -> {
                    current.remove(token)
                }
            }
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
                            override fun onMetadataChanged(metadata: MediaMetadata?) {
                                if (controller !in callbacks) return
                                val token = controller.sessionToken
                                val previous = current[token] ?: return
                                if (metadata == null && previous.transitioning) return
                                current[token] = previous.copy(metadata = metadata)
                                publish()
                            }

                            override fun onPlaybackStateChanged(state: PlaybackState?) {
                                if (controller !in callbacks) return
                                val previous = current[controller.sessionToken]
                                val metadata =
                                    previous?.takeUnless { it.transitioning }?.metadata ?: runCatching { controller.metadata }.getOrNull()
                                update(controller, state, metadata)
                                publish()
                            }

                            override fun onSessionDestroyed() {
                                val removed = callbacks.remove(controller) ?: return
                                unregister { controller.unregisterCallback(removed) }
                                current.remove(controller.sessionToken)
                                publish()
                            }
                        }
                    if (runCatching { controller.registerCallback(callback) }.isSuccess) {
                        callbacks[controller] = callback
                        update(
                            controller,
                            runCatching { controller.playbackState }.getOrNull(),
                            runCatching { controller.metadata }.getOrNull(),
                        )
                    }
                }
                current.keys.retainAll(callbacks.keys.map { it.sessionToken }.toSet())
                publish()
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
