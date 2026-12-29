package app.mugi.reader.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.core.content.ContextCompat

/**
 * Pauses playback for the phone (spec 005 FR-01): headphones unplugged, or another app taking audio focus.
 * Only a short focus loss, such as a call, resumes by itself. Main thread only.
 */
class Interruptions(private val context: Context, private val pause: () -> Unit, private val resume: () -> Unit) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var hasFocus = false
    /** Paused by a short focus loss: keep the request, because its end is reported through it. */
    private var waiting = false

    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
        .setOnAudioFocusChangeListener(::onFocusChange)
        .build()

    private val noisy = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { cancelResume(); pause() }
    }

    fun start() {
        ContextCompat.registerReceiver(context, noisy, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    fun stop() {
        context.unregisterReceiver(noisy)
        cancelResume()
        abandon()
    }

    /** Call whenever playback starts or pauses, for any reason. */
    fun onPlaying(playing: Boolean) {
        if (!playing) { if (!waiting) abandon(); return }
        waiting = false
        if (hasFocus) return
        hasFocus = audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (!hasFocus) pause() // for example during a call
    }

    /** The user left or decided for themselves: the end of a short interruption must not start playback. */
    fun cancelResume() {
        if (!waiting) return
        waiting = false
        abandon()
    }

    private fun onFocusChange(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> if (waiting) { waiting = false; hasFocus = true; resume() }
            AudioManager.AUDIOFOCUS_LOSS -> { waiting = false; abandon(); pause() }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> if (hasFocus) { hasFocus = false; waiting = true; pause() }
        }
    }

    private fun abandon() { audio.abandonAudioFocusRequest(request); hasFocus = false }
}
