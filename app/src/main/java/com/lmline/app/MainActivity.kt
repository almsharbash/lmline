package com.lmline.app

import android.net.Uri
import android.os.Bundle
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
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

private val BrandBlue = LMLinePalette.primary
private val ChatText = LMLinePalette.textPrimary
private data class Chat(val name: String, val preview: String, val time: String, val unread: Int = 0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LMLineTheme {
                val repository = remember {
                    RoomLocalMessageRepository(LMLineDatabase.getInstance(this@MainActivity).messageDao())
                }
                LMLineApp(repository)
            }
        }
    }
}

@Composable
private fun LMLineApp(repository: LocalMessageRepository) {
    var selected by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    val chats = remember {
        listOf(
            Chat("أحمد", "أهلاً، كيف حالك؟", "10:42", 2),
            Chat("العائلة", "سارة: وصلت الآن", "09:18", 4),
            Chat("محمد", "تم إرسال الصورة", "أمس"),
            Chat("فريق العمل", "موعدنا غداً إن شاء الله", "أمس")
        )
    }
    if (selected != null) {
        ConversationScreen(name = selected!!, repository = repository, onBack = { selected = null })
    } else {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            Row(
                Modifier.fillMaxWidth().background(BrandBlue).padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("LM Line", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("مراسلة واتصال", color = Color.White.copy(alpha = .82f), fontSize = 12.sp)
                }
                IconButton(onClick = { tab = 3 }) {
                    Icon(Icons.Default.Settings, "الإعدادات", tint = Color.White)
                }
                IconButton(onClick = { }) {
                    Icon(Icons.Default.MoreVert, "المزيد", tint = Color.White)
                }
            }
            Row(Modifier.fillMaxWidth().background(BrandBlue)) {
                listOf("المحادثات", "الحالة", "المكالمات").forEachIndexed { index, label ->
                    Column(
                        Modifier.weight(1f).clickable { tab = index }.padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(label, color = Color.White, fontWeight = if (tab == index) FontWeight.Bold else FontWeight.Normal)
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.width(42.dp).height(3.dp).background(if (tab == index) Color.White else Color.Transparent))
                    }
                }
            }
            when (tab) {
                0 -> LazyColumn {
                    item { Text("بحث في المحادثات", Modifier.fillMaxWidth().padding(16.dp), color = LMLinePalette.textSecondary) }
                    items(chats) { chat ->
                        Row(
                            Modifier.fillMaxWidth().clickable { selected = chat.name }.padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(52.dp).clip(CircleShape).background(LMLinePalette.surfaceVariant), contentAlignment = Alignment.Center) {
                                Text(chat.name.take(1), color = BrandBlue, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text(chat.name, color = ChatText, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(chat.preview, color = LMLinePalette.textSecondary, fontSize = 13.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(chat.time, color = LMLinePalette.textSecondary, fontSize = 11.sp)
                                if (chat.unread > 0) {
                                    Spacer(Modifier.height(5.dp))
                                    Box(Modifier.clip(CircleShape).background(LMLinePalette.accent).padding(horizontal = 7.dp, vertical = 3.dp)) {
                                        Text(chat.unread.toString(), color = Color.White, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = LMLinePalette.divider, modifier = Modifier.padding(start = 80.dp))
                    }
                }
                1 -> CenterLabel("الحالة — قيد التطوير")
                2 -> CenterLabel("المكالمات — قيد التطوير")
                else -> CenterLabel("إعدادات LM Line — قيد التطوير")
            }
        }
    }
}

@Composable
private fun CenterLabel(value: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(value, color = LMLinePalette.textSecondary) }
}

@Composable
private fun ConversationScreen(name: String, repository: LocalMessageRepository, onBack: () -> Unit) {
    var backgroundUri by remember { mutableStateOf<Uri?>(null) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val messages by repository.observeMessages(name).collectAsState(initial = emptyList())
    val backgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) backgroundUri = uri
    }
    val attachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            scope.launch { repository.saveAttachment(name, uri.toString()) }
        }
    }

    Column(Modifier.fillMaxSize().background(LMLinePalette.canvas)) {
        Row(
            Modifier.fillMaxWidth().background(BrandBlue).padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "رجوع", tint = Color.White) }
            Box(Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = .2f)), contentAlignment = Alignment.Center) {
                Text(name.take(1), color = Color.White, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(name, color = Color.White, fontWeight = FontWeight.SemiBold)
                Text("LM Line", color = Color.White.copy(alpha = .75f), fontSize = 11.sp)
            }
            IconButton(onClick = { }) { Icon(Icons.Default.VideoCall, "مكالمة فيديو", tint = Color.White) }
            IconButton(onClick = { }) { Icon(Icons.Default.Call, "اتصال", tint = Color.White) }
            IconButton(onClick = { backgroundPicker.launch("image/*") }) { Icon(Icons.Default.Photo, "تغيير خلفية المحادثة", tint = Color.White) }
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
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Fit
                                )
                            }
                            if (item.text.isNotBlank()) Text(item.text, color = ChatText)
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
                Icon(Icons.Default.AttachFile, "إرفاق صورة من المعرض", tint = BrandBlue)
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
                        message = ""
                        scope.launch { repository.saveText(name, textToSave) }
                    }
                },
                enabled = message.isNotBlank()
            ) {
                Icon(Icons.Default.Send, "حفظ الرسالة محلياً (غير مرسلة عبر الشبكة)", tint = BrandBlue)
            }
        }
    }
}
