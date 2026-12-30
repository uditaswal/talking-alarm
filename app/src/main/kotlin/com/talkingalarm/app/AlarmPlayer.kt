package com.talkingalarm.app

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.format.DateFormat
import android.util.Log
import com.talkingalarm.core.contract.PhraseOrder
import com.talkingalarm.core.contract.SoundType
import java.time.LocalTime
import java.util.Locale

data class Sound(
    val type: SoundType,
    val label: String,
    val order: PhraseOrder = PhraseOrder.TIME_FIRST,
    val ringtoneUri: String? = null,
    val volumePercent: Int = 80,
    val gradual: Boolean = false,
    val vibrate: Boolean = true,
    /** Replaces the spoken time, for timers. */
    val fixedSentence: String? = null,
)

/** Plays one sound at a time. Main thread only. */
class AlarmPlayer(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val vibrator = context.getSystemService(Vibrator::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private var media: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var previousVolume: Int? = null
    private var startedAt = 0L
    private var session = 0

    /** Loops until [stop]. With [once], plays a single time and calls [onDone]. */
    fun play(sound: Sound, once: Boolean = false, onDone: () -> Unit = {}) {
        stop()
        val current = ++session
        startedAt = System.currentTimeMillis()
        setStreamVolume(sound.volumePercent)
        if (sound.vibrate) vibrate(once)
        when (sound.type) {
            SoundType.TALKING -> speakLoop(sound, current, once, onDone)
            SoundType.RINGTONE -> ringtone(sound, once, onDone)
            SoundType.BEEP -> raw(R.raw.beep, sound, once, onDone)
        }
        if (sound.gradual && !once) ramp(sound, current)
    }

    fun stop() {
        session++
        handler.removeCallbacksAndMessages(null)
        media?.release()
        media = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        vibrator.cancel()
        previousVolume?.let { runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, it, 0) } }
        previousVolume = null
    }

    /** Vibration and a quiet beep, for use during a phone call. */
    fun quietAlert() {
        stop()
        vibrate(once = false)
        media = create(Uri.parse("android.resource://${context.packageName}/${R.raw.beep}"), looping = true)?.apply {
            setVolume(0.15f, 0.15f)
            start()
        }
    }

    fun vibrateOnly() {
        stop()
        vibrate(once = false)
    }

    private fun setStreamVolume(percent: Int) {
        runCatching {
            previousVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM)
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            audio.setStreamVolume(AudioManager.STREAM_ALARM, (max * percent.coerceIn(0, 100) + 50) / 100, 0)
        }.onFailure { Log.w(TAG, "could not set alarm volume", it) }
    }

    private fun gain(sound: Sound): Float {
        if (!sound.gradual) return 1f
        val elapsed = System.currentTimeMillis() - startedAt
        return (0.1f + 0.9f * elapsed / RAMP_MILLIS).coerceIn(0.1f, 1f)
    }

    private fun mediaGain(sound: Sound): Float =
        gain(sound) * if (sound.type == SoundType.TALKING) TUNE_GAIN else 1f

    private fun ramp(sound: Sound, current: Int) {
        if (current != session) return
        media?.let { m -> mediaGain(sound).let { m.setVolume(it, it) } }
        if (System.currentTimeMillis() - startedAt < RAMP_MILLIS) handler.postDelayed({ ramp(sound, current) }, 500)
    }

    private fun create(uri: Uri, looping: Boolean): MediaPlayer? {
        val player = MediaPlayer()
        return try {
            player.setAudioAttributes(attributes)
            player.setDataSource(context, uri)
            player.isLooping = looping
            player.prepare()
            player
        } catch (e: Exception) {
            Log.w(TAG, "cannot play $uri", e)
            player.release()
            null
        }
    }

    private fun raw(res: Int, sound: Sound, once: Boolean, onDone: () -> Unit) {
        val uri = Uri.parse("android.resource://${context.packageName}/$res")
        media = create(uri, looping = !once)?.apply {
            mediaGain(sound).let { setVolume(it, it) }
            if (once) setOnCompletionListener { onDone() }
            start()
        }
        if (media == null) onDone()
    }

    private fun ringtone(sound: Sound, once: Boolean, onDone: () -> Unit) {
        val uri = sound.ringtoneUri?.let(Uri::parse)
            ?: RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
        val player = uri?.let { create(it, looping = !once) }
        if (player == null) {
            raw(R.raw.beep, sound, once, onDone)
            return
        }
        media = player
        mediaGain(sound).let { player.setVolume(it, it) }
        if (once) {
            player.setOnCompletionListener { onDone() }
            handler.postDelayed({ onDone() }, PREVIEW_MILLIS)
        }
        player.start()
    }

    private fun speakLoop(sound: Sound, current: Int, once: Boolean, onDone: () -> Unit) {
        if (!once) raw(R.raw.tune, sound, once = false) {}
        var ready = false
        fun fallBackToBeep() {
            if (current != session) return
            Log.w(TAG, "speech unavailable, beeping")
            tts?.shutdown()
            tts = null
            media?.release()
            raw(R.raw.beep, sound.copy(type = SoundType.BEEP), once, onDone)
        }
        val timeout = Runnable { if (!ready) fallBackToBeep() }
        handler.postDelayed(timeout, TTS_TIMEOUT_MILLIS)

        fun say() {
            if (current != session) return
            val text = sound.fixedSentence ?: context.app.composer.sentence(
                LocalTime.now(), sound.label, sound.order, DateFormat.is24HourFormat(context),
            )
            Log.i(TAG, "say: $text")
            val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, gain(sound)) }
            if (tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "u$current") != TextToSpeech.SUCCESS) fallBackToBeep()
        }

        fun finished() {
            handler.post {
                if (current != session) return@post
                if (once) onDone() else handler.postDelayed({ say() }, REPEAT_GAP_MILLIS)
            }
        }

        tts = TextToSpeech(context) { status ->
            // Posted so that `tts` is assigned even if the engine answers immediately.
            handler.post {
                if (current != session || tts == null) return@post
                val engine = tts ?: return@post
                if (status != TextToSpeech.SUCCESS || engine.setLanguage(Locale.US) < TextToSpeech.LANG_AVAILABLE) {
                    fallBackToBeep()
                    return@post
                }
                ready = true
                handler.removeCallbacks(timeout)
                engine.setAudioAttributes(attributes)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) = finished()

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        handler.post { fallBackToBeep() }
                    }
                })
                say()
            }
        }
    }

    private fun vibrate(once: Boolean) {
        if (!vibrator.hasVibrator()) return
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 600, 800), if (once) -1 else 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, attributes)
        }
    }

    private companion object {
        const val RAMP_MILLIS = 30_000f
        const val TUNE_GAIN = 0.25f
        const val TTS_TIMEOUT_MILLIS = 3_000L
        const val REPEAT_GAP_MILLIS = 3_000L
        const val PREVIEW_MILLIS = 10_000L
    }
}
