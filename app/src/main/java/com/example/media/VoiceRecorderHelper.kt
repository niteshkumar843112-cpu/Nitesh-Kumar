package com.example.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File

data class VoiceNoteRecording(
    val filePath: String,
    val fileName: String,
    val durationSec: Long,
)

class VoiceRecorderHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startMillis: Long = 0L

    private var player: MediaPlayer? = null
    private var playingPath: String? = null

    fun startRecording(): Boolean {
        return try {
            stopRecording()
            val dir = File(context.cacheDir, "voice_notes").apply { mkdirs() }
            val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
            currentFile = file
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(64000)
            mr.setAudioSamplingRate(22050)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            startMillis = System.currentTimeMillis()
            true
        } catch (e: Exception) {
            Log.w("VoiceRecorder", "Unable to start recording: ${e.message}")
            releaseRecorder()
            false
        }
    }

    fun stopRecording(): VoiceNoteRecording? {
        val mr = recorder ?: return null
        val file = currentFile
        val elapsedSec = ((System.currentTimeMillis() - startMillis) / 1000L).coerceAtLeast(1L)
        return try {
            mr.stop()
            releaseRecorder()
            if (file != null && file.exists() && file.length() > 0L) {
                VoiceNoteRecording(
                    filePath = file.absolutePath,
                    fileName = file.name,
                    durationSec = elapsedSec,
                )
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w("VoiceRecorder", "Stop recording failed: ${e.message}")
            releaseRecorder()
            null
        }
    }

    fun cancelRecording() {
        val file = currentFile
        releaseRecorder()
        file?.delete()
    }

    fun togglePlay(path: String, onFinished: () -> Unit): Boolean {
        if (playingPath == path && player?.isPlaying == true) {
            stopPlayback()
            onFinished()
            return false
        }
        stopPlayback()
        val file = File(path)
        if (!file.exists()) {
            onFinished()
            return false
        }
        return try {
            player = MediaPlayer().apply {
                setDataSource(path)
                prepare()
                setOnCompletionListener {
                    stopPlayback()
                    onFinished()
                }
                start()
            }
            playingPath = path
            true
        } catch (e: Exception) {
            Log.w("VoicePlayer", "Playback error: ${e.message}")
            stopPlayback()
            onFinished()
            false
        }
    }

    fun stopPlayback() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        playingPath = null
    }

    private fun releaseRecorder() {
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        currentFile = null
    }

    fun releaseAll() {
        cancelRecording()
        stopPlayback()
    }
}
