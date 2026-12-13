package com.droid.ringcut.feature.editor.repository

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Plays a part of a song. Call on the main thread. */
interface Preview {
    val isPlaying: StateFlow<Boolean>
    fun play(uri: String, startMs: Long, endMs: Long)

    /** Where playback is in the song. */
    fun positionMs(): Long
    fun stop()
    fun release()
}

class ExoPreview(private val context: Context) : Preview {
    private val playing = MutableStateFlow(false)
    override val isPlaying = playing.asStateFlow()

    private var player: ExoPlayer? = null
    private var startMs = 0L

    override fun play(uri: String, startMs: Long, endMs: Long) {
        this.startMs = startMs
        val player = player ?: newPlayer().also { player = it }
        val clip = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(startMs)
            .setEndPositionMs(endMs)
            .build()
        player.setMediaItem(MediaItem.Builder().setUri(uri).setClippingConfiguration(clip).build())
        player.prepare()
        player.play()
        playing.value = true
    }

    override fun positionMs(): Long = startMs + (player?.currentPosition ?: 0)

    override fun stop() {
        player?.stop()
        playing.value = false
    }

    override fun release() {
        player?.release()
        player = null
        playing.value = false
    }

    @OptIn(UnstableApi::class)
    private fun newPlayer() = ExoPlayer.Builder(context, songSources(context)).build().apply {
        val attributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        setAudioAttributes(attributes, /* handleAudioFocus = */ true)
        setHandleAudioBecomingNoisy(true)
        addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                playing.value = player.playWhenReady &&
                    (player.playbackState == Player.STATE_BUFFERING || player.playbackState == Player.STATE_READY)
            }
        })
    }
}
