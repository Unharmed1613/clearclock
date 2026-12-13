package de.privat.uhr.alarm.ring

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log

/** Spielt einen Weckton in Schleife auf dem Alarm-Stream, langsam lauter werdend, optional mit Vibration. */
class Ringer(private val context: Context) {
    private var player: MediaPlayer? = null
    private var tone: ToneGenerator? = null
    private var ringtone: Ringtone? = null
    private val handler = Handler(Looper.getMainLooper())
    private var fadeStep = 0

    private val vibrator: Vibrator by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
    }

    fun start(uri: Uri?, vibrate: Boolean) {
        stop()
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val candidates = listOfNotNull(
            uri,
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
        )
        for (u in candidates) {
            if (playWithMediaPlayer(u, attrs)) break
            // Gewählter Ton nicht direkt lesbar (z. B. Datei im Medienspeicher ohne Leserecht der App):
            // über Ringtone abspielen, das notfalls das System abspielen lässt, statt auf den Standard auszuweichen.
            if (u == uri && playWithRingtone(u, attrs)) break
        }
        if (player == null && ringtone == null) {
            // Kein Ton ladbar (z. B. Medien vor dem ersten Entsperren gesperrt) → Systempiepton statt Stille.
            tone = runCatching { ToneGenerator(AudioManager.STREAM_ALARM, ToneGenerator.MAX_VOLUME) }.getOrNull()
                ?.also { it.startTone(ToneGenerator.TONE_SUP_RINGTONE, -1) }
        }
        fadeStep = 0
        handler.post(fade)
        if (vibrate) {
            val effect = VibrationEffect.createWaveform(longArrayOf(0, 600, 400, 600, 1400), 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                vibrator.vibrate(effect, android.os.VibrationAttributes.createForUsage(android.os.VibrationAttributes.USAGE_ALARM))
            } else {
                @Suppress("DEPRECATION") vibrator.vibrate(effect, attrs)
            }
        }
    }

    private fun playWithMediaPlayer(u: Uri, attrs: AudioAttributes): Boolean = try {
        player = MediaPlayer().apply {
            setAudioAttributes(attrs)
            setDataSource(context, u)
            isLooping = true
            setVolume(MIN_VOLUME, MIN_VOLUME)
            prepare()
            start()
        }
        true
    } catch (e: Exception) {
        Log.w(TAG, "MediaPlayer kann $u nicht abspielen", e)
        player?.release()
        player = null
        false
    }

    private fun playWithRingtone(u: Uri, attrs: AudioAttributes): Boolean {
        // Schleife und Lautstärke gibt es bei Ringtone erst ab Android 9.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return try {
            val r = RingtoneManager.getRingtone(context, u) ?: return false
            r.audioAttributes = attrs
            r.isLooping = true
            r.volume = MIN_VOLUME
            r.play()
            ringtone = r
            true
        } catch (e: Exception) {
            Log.w(TAG, "Ringtone kann $u nicht abspielen", e)
            false
        }
    }

    private val fade = object : Runnable {
        override fun run() {
            if (player == null && ringtone == null) return
            fadeStep++
            val v = (MIN_VOLUME + (1f - MIN_VOLUME) * fadeStep / FADE_STEPS).coerceAtMost(1f)
            player?.setVolume(v, v)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) ringtone?.volume = v
            if (fadeStep < FADE_STEPS) handler.postDelayed(this, FADE_MS / FADE_STEPS)
        }
    }

    fun stop() {
        handler.removeCallbacks(fade)
        player?.runCatching { stop(); release() }
        player = null
        ringtone?.runCatching { stop() }
        ringtone = null
        tone?.runCatching { stopTone(); release() }
        tone = null
        vibrator.cancel()
    }

    private companion object {
        const val TAG = "Ringer"
        const val MIN_VOLUME = 0.1f
        const val FADE_MS = 30_000L
        const val FADE_STEPS = 30
    }
}
