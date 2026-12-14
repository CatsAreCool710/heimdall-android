// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Log
import fail.terrible.dev.heimdall.audio.VoiceOutput
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/**
 * Whether voice plays after a restart: Android 17's background audio hardening can silence
 * an AudioTrack, without an error, for a service started while the app was not visible. This
 * plays a stream as incoming turns will (to the chosen [VoiceOutput], transient ducking focus,
 * written as it is made) and logs what Android says, under the tag [TAG]. What the hardening did
 * is read with `adb shell dumpsys audio` (its AudioHardening lines).
 */
object VoiceTest {
    const val TAG = "HeimdallVoiceTest"
    private const val PREFS = "voice_test"
    private const val ARMED = "after_restart"
    private const val RATE = 48_000
    private const val SECONDS = 20

    fun armed(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(ARMED, false)

    fun arm(context: Context, on: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(ARMED, on).apply()
    }

    /** Plays for [SECONDS]: a short beep each second, a stream as a turn is. */
    suspend fun play(context: Context, reason: String) {
        val audio = context.getSystemService(AudioManager::class.java)
        val output = VoiceOutput.saved(context)
        val attributes = output.attributes()
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attributes)
            .build()
        val granted = audio.requestAudioFocus(focus)
        Log.i(TAG, "start ($reason): focus ${focusName(granted)}, ${output.begin(audio)}")
        val frame = RATE / 50 // 20 ms, as a turn's frames
        val track = AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setSampleRate(RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(frame * 4 * 10)
            .build()
        try {
            track.play()
            Log.i(TAG, "playing: state ${track.playState}, session ${track.audioSessionId}")
            val samples = FloatArray(frame)
            var n = 0L
            for (f in 0 until SECONDS * 50) {
                for (i in samples.indices) {
                    val inBeep = (n % RATE) < RATE * 3 / 10
                    samples[i] = if (inBeep) (0.2 * sin(2 * PI * 660 * n / RATE)).toFloat() else 0f
                    n++
                }
                val written = track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
                if (written < 0) Log.w(TAG, "write failed: $written")
                if (f % 250 == 0) report(audio, track)
            }
            delay(300)
            report(audio, track)
        } catch (e: Exception) {
            Log.w(TAG, "failed: $e")
        } finally {
            runCatching { track.stop() }
            track.release()
            output.end(audio)
            audio.abandonAudioFocusRequest(focus)
            Log.i(TAG, "done ($reason)")
        }
    }

    private fun report(audio: AudioManager, track: AudioTrack) {
        val mine = audio.activePlaybackConfigurations.filter { it.audioAttributes.usage == track.audioAttributes.usage }
        Log.i(TAG, "head ${track.playbackHeadPosition}, state ${track.playState}, device ${track.routedDevice?.type}, playback configurations: $mine")
    }

    private fun focusName(result: Int) = when (result) {
        AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> "granted"
        AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> "delayed"
        else -> "refused"
    }
}
