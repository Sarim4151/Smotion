package com.sarim.smotion.audio

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri

/**
 * Lightweight audio preview helper that plays the active scene's voiceover slice (startMs..endMs)
 * and optional BGM in sync with the live animated preview, honoring voiceGain & bgmGain sliders.
 */
class SceneAudioPreviewPlayer {

    private var player: MediaPlayer? = null
    private var bgmPlayer: MediaPlayer? = null

    fun startSlice(
        context: Context,
        uri: Uri?,
        startMs: Long,
        voiceGain: Float = 1.0f,
        bgmUri: Uri? = null,
        bgmGain: Float = 1.0f
    ) {
        stop()
        if (uri != null) {
            runCatching {
                val vol = voiceGain.coerceIn(0f, 1.5f).coerceAtMost(1f)
                val mp = MediaPlayer().apply {
                    setDataSource(context, uri)
                    prepare()
                    setVolume(vol, vol)
                    seekTo(startMs.toInt().coerceAtLeast(0))
                    start()
                }
                player = mp
            }
        }
        if (bgmUri != null) {
            runCatching {
                val bgmVol = (0.24f * bgmGain.coerceIn(0f, 2f)).coerceIn(0f, 1f)
                val bp = MediaPlayer().apply {
                    setDataSource(context, bgmUri)
                    prepare()
                    isLooping = true
                    setVolume(bgmVol, bgmVol)
                    seekTo((startMs % duration.coerceAtLeast(1000)).toInt().coerceAtLeast(0))
                    start()
                }
                bgmPlayer = bp
            }
        }
    }

    fun seekTo(ms: Long) {
        runCatching {
            player?.seekTo(ms.toInt().coerceAtLeast(0))
        }
    }

    fun stop() {
        runCatching {
            player?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        runCatching {
            bgmPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        player = null
        bgmPlayer = null
    }
}
