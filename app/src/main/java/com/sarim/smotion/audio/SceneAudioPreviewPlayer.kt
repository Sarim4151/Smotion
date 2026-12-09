package com.sarim.smotion.audio

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri

/**
 * Lightweight audio preview helper that plays the active scene's voiceover slice (startMs..endMs)
 * in sync with the live animated preview in the Scene Director.
 */
class SceneAudioPreviewPlayer {

    private var player: MediaPlayer? = null

    fun startSlice(context: Context, uri: Uri?, startMs: Long) {
        stop()
        if (uri == null) return
        runCatching {
            val mp = MediaPlayer().apply {
                setDataSource(context, uri)
                prepare()
                seekTo(startMs.toInt().coerceAtLeast(0))
                start()
            }
            player = mp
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
        player = null
    }
}
