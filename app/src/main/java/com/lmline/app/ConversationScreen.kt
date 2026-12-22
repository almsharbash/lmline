package com.lmline.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

/**
 * Conversation UI backed by local persistence only.
 *
 * Network delivery and end-to-end encryption are intentionally not implied
 * by this screen; those capabilities require separate, tested data layers.
 */
@Composable
internal fun ConversationScreen(
    name: String,
    repository: LocalMessageRepository,
    onBack: () -> Unit
) {
    var backgroundUri by remember { mutableStateOf<Uri?>(null) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val messages by repository.observeMessages(name).collectAsState(initial = emptyList())

    val backgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) backgroundUri = uri
    }
    val attachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val permissionGranted = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }.isSuccess

            if (permissionGranted) {
                scope.launch {
                    runCatching { repository.saveAttachment(name, uri.toString()) }
                        .onFailure {
                            snackbarHostState.showSnackbar("تعذر حفظ المرفق محلياً. حاول مرة أخرى.")
                        }
                }
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar("تعذر الاحتفاظ بصلاحية الوصول إلى الملف؛ لم يُحفظ المرفق.")
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(LMLinePalette.canvas)) {
        Row(
            Modifier.fillMaxWidth().background(LMLinePalette.primary).padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, "رجوع", tint = Color.White)
            }
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = .2f)),
                contentAlignment = Alignment.Center
            ) {
                Text(name.take(1), color = Color.White, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(name, color = Color.White, fontWeight = FontWeight.SemiBold)
                Text("LM Line", color = Color.White.copy(alpha = .75f), fontSize = 11.sp)
            }
            // Calls remain visible as planned features, but are disabled until real call
            // infrastructure is implemented; avoid presenting inert controls as functional.
            IconButton(onClick = { }, enabled = false) {
                Icon(Icons.Default.VideoCall, "مكالمات الفيديو غير مفعلة بعد", tint = Color.White)
            }
            IconButton(onClick = { }, enabled = false) {
                Icon(Icons.Default.Call, "المكالمات الصوتية غير مفعلة بعد", tint = Color.White)
            }
            IconButton(onClick = { backgroundPicker.launch("image/*") }) {
                Icon(Icons.Default.Photo, "تغيير خلفية المحادثة", tint = Color.White)
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (backgroundUri == null) {
                Image(
                    painter = painterResource(R.drawable.chat_bg),
                    contentDescription = "الخلفية الافتراضية للمحادثة",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                AsyncImage(
                    model = backgroundUri,
                    contentDescription = "خلفية المحادثة المختارة",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.Bottom
            ) {
                item {
                    Text(
                        "محادثة تجريبية — لم يتم تفعيل التشفير أو الإرسال الشبكي بعد",
                        Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        color = LMLinePalette.textPrimary,
                        fontSize = 11.sp
                    )
                }
                items(messages, key = { it.id }) { item ->
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Column(
                            Modifier.widthIn(max = 280.dp).clip(RoundedCornerShape(12.dp))
                                .background(LMLinePalette.outgoingBubble).padding(9.dp)
                        ) {
                            if (item.attachmentUri != null) {
                                AsyncImage(
                                    model = Uri.parse(item.attachmentUri),
                                    contentDescription = "صورة مرفقة",
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Fit
                                )
                            }
                            if (item.text.isNotBlank()) {
                                Text(item.text, color = LMLinePalette.textPrimary)
                            }
                        }
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().background(LMLinePalette.canvas).padding(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { attachmentPicker.launch(arrayOf("image/*")) }) {
                Icon(Icons.Default.AttachFile, "إرفاق صورة من المعرض", tint = LMLinePalette.primary)
            }
            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("اكتب رسالة") },
                shape = RoundedCornerShape(24.dp),
                singleLine = true
            )
            IconButton(
                onClick = {
                    if (message.isNotBlank()) {
                        val textToSave = message.trim()
                        scope.launch {
                            runCatching { repository.saveText(name, textToSave) }
                                .onSuccess { message = "" }
                                .onFailure {
                                    snackbarHostState.showSnackbar("تعذر حفظ الرسالة محلياً. لم تُحذف من مربع الكتابة.")
                                }
                        }
                    }
                },
                enabled = message.isNotBlank()
            ) {
                Icon(
                    Icons.Default.Send,
                    "حفظ الرسالة محلياً (غير مرسلة عبر الشبكة)",
                    tint = LMLinePalette.primary
                )
            }
        }
        SnackbarHost(hostState = snackbarHostState)
    }
}
