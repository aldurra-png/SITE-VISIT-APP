package com.example.voice

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File
import java.util.UUID

/**
 * Explicit tap-to-record wrapper (no background listening or continuous meeting recording).
 * Automatically stops and releases resources when leaving the capture screen.
 */
class VoiceRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var currentFile: File? = null
    private var recording = false
    private var paused = false

    val activeFile: File? get() = currentFile
    val isRecording: Boolean get() = recording
    val isPaused: Boolean get() = paused

    fun startRecording(outputDir: File): Result<File> {
        stopPlayback()
        releaseRecorder()
        return try {
            if (!outputDir.exists()) outputDir.mkdirs()
            val outFile = File(outputDir, "note_${UUID.randomUUID()}.m4a")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(64_000)
            r.setAudioSamplingRate(16_000)
            r.setOutputFile(outFile.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            currentFile = outFile
            recording = true
            paused = false
            Result.success(outFile)
        } catch (e: Exception) {
            Log.e("VoiceRecorder", "Failed starting recording", e)
            releaseRecorder()
            Result.failure(e)
        }
    }

    fun pauseRecording(): Boolean {
        return try {
            if (recording && !paused) {
                recorder?.pause()
                paused = true
                true
            } else false
        } catch (e: Exception) {
            Log.w("VoiceRecorder", "Pause failed", e)
            false
        }
    }

    fun resumeRecording(): Boolean {
        return try {
            if (recording && paused) {
                recorder?.resume()
                paused = false
                true
            } else false
        } catch (e: Exception) {
            Log.w("VoiceRecorder", "Resume failed", e)
            false
        }
    }

    fun stopRecording(): File? {
        val file = currentFile
        if (recording) {
            runCatching { recorder?.stop() }
                .onFailure { Log.w("VoiceRecorder", "Stop recording threw", it) }
        }
        releaseRecorder()
        recording = false
        paused = false
        return if (file != null && file.exists() && file.length() > 0L) file else null
    }

    fun currentAmplitudeNormalized(): Float {
        if (!recording || paused) return 0f
        val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
        return (amp / 18_000f).coerceIn(0f, 1f)
    }

    fun playFile(file: File, onComplete: () -> Unit): Result<Unit> {
        stopPlayback()
        return try {
            val mp = MediaPlayer()
            mp.setDataSource(file.absolutePath)
            mp.setOnCompletionListener {
                stopPlayback()
                onComplete()
            }
            mp.prepare()
            mp.start()
            player = mp
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("VoiceRecorder", "Playback failed", e)
            stopPlayback()
            Result.failure(e)
        }
    }

    fun stopPlayback() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
    }

    fun deleteRecording() {
        stopPlayback()
        stopRecording()
        currentFile?.delete()
        currentFile = null
    }

    fun releaseAll() {
        stopPlayback()
        if (recording) {
            runCatching { recorder?.stop() }
        }
        releaseRecorder()
        recording = false
        paused = false
    }

    private fun releaseRecorder() {
        runCatching { recorder?.release() }
        recorder = null
    }
}
