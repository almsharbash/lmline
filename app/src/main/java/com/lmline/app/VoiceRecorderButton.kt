package com.lmline.app

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File

/** Records a voice note locally; it is not uploaded or sent to another user. */
@Composable
internal fun VoiceRecorderButton(onAudioSaved: (Uri) -> Unit) {
    val context = LocalContext.current
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var outputFile by remember { mutableStateOf<File?>(null) }
    var recording by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun startRecording() {
        val directory = File(context.filesDir, "voice_notes")
        if (!directory.exists() && !directory.mkdirs()) {
            message = "تعذر إنشاء مجلد التسجيلات"
            return
        }
        val file = File(directory, "voice-" + System.currentTimeMillis() + ".m4a")
        val media = MediaRecorder()
        try {
            media.setAudioSource(MediaRecorder.AudioSource.MIC)
            media.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            media.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            media.setAudioEncodingBitRate(128000)
            media.setAudioSamplingRate(44100)
            media.setOutputFile(file.absolutePath)
            media.prepare()
            media.start()
            recorder = media
            outputFile = file
            recording = true
            message = "جارٍ التسجيل…"
        } catch (_: Exception) {
            runCatching { media.reset() }
            runCatching { media.release() }
            file.delete()
            message = "تعذر بدء التسجيل؛ تحقق من إذن الميكروفون"
        }
    }

    fun stopRecording(save: Boolean) {
        val active = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        recording = false
        val valid = if (active != null) runCatching { active.stop(); true }.getOrDefault(false) else false
        if (active != null) {
            runCatching { active.reset() }
            runCatching { active.release() }
        }
        if (save && valid && file != null && file.exists() && file.length() > 0L) {
            val uri = runCatching {
                FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            }.getOrNull()
            if (uri != null) {
                message = "تم حفظ التسجيل على هذا الجهاز"
                onAudioSaved(uri)
            } else {
                file.delete()
                message = "تعذر تجهيز ملف التسجيل"
            }
        } else {
            file?.delete()
            message = if (save) "التسجيل قصير جداً أو لم يكتمل" else null
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startRecording()
        else message = "يلزم السماح باستخدام الميكروفون لتسجيل رسالة صوتية"
    }

    DisposableEffect(Unit) {
        onDispose {
            val active = recorder
            recorder = null
            if (active != null) {
                runCatching { active.stop() }
                runCatching { active.reset() }
                runCatching { active.release() }
            }
            outputFile?.delete()
            outputFile = null
        }
    }

    Column {
        IconButton(onClick = {
            if (recording) stopRecording(save = true)
            else {
                message = null
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) startRecording()
                else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }) {
            Icon(
                imageVector = if (recording) Icons.Default.Stop else Icons.Default.Mic,
                contentDescription = if (recording) "إيقاف وحفظ التسجيل" else "تسجيل رسالة صوتية"
            )
        }
        message?.let { Text(it, style = androidx.compose.material3.MaterialTheme.typography.labelSmall) }
    }
}
