package com.lmline.app

import android.os.Bundle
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.BitmapFactory
import android.net.Uri

private val Green = Color(0xFF075E54)
private val Pale = Color(0xFFECE5DD)
private data class Chat(val name: String, val preview: String, val time: String, val unread: Int = 0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = lightColorScheme(primary = Green, secondary = Color(0xFF25D366))) { LMLineApp() } }
    }
}

@Composable
private fun LMLineApp() {
    var selected by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf(0) }
    val chats = remember { listOf(
        Chat("أحمد", "أهلاً، كيف حالك؟", "10:42", 2),
        Chat("العائلة", "سارة: وصلت الآن", "09:18", 4),
        Chat("محمد", "تم إرسال الصورة", "أمس"),
        Chat("فريق العمل", "موعدنا غداً إن شاء الله", "أمس")
    ) }
    if (selected != null) {
        ConversationScreen(name = selected!!, onBack = { selected = null })
    } else {
        Column(Modifier.fillMaxSize().background(Color.White)) {
            Row(Modifier.fillMaxWidth().background(Green).padding(horizontal = 18.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("LM Line", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("المحادثات والاتصال", color = Color.White.copy(alpha = .8f), fontSize = 12.sp)
                }
                IconButton(onClick = { tab = 3 }) { Icon(Icons.Default.Settings, "الإعدادات", tint = Color.White) }
                IconButton(onClick = { }) { Icon(Icons.Default.MoreVert, "المزيد", tint = Color.White) }
            }
            Row(Modifier.fillMaxWidth().background(Green), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("المحادثات", "الحالة", "المكالمات").forEachIndexed { i, label ->
                    Text(label, Modifier.weight(1f).clickable { tab = i }.padding(vertical = 14.dp), color = Color.White, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal)
                }
            }
            when (tab) {
                0 -> LazyColumn {
                    item { Text("بحث", Modifier.fillMaxWidth().padding(16.dp), color = Color.Gray) }
                    items(chats) { chat ->
                        Row(Modifier.fillMaxWidth().clickable { selected = chat.name }.padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(52.dp).clip(CircleShape).background(Color(0xFFE1E8E5)), contentAlignment = Alignment.Center) {
                                Text(chat.name.take(1), color = Green, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text(chat.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(chat.preview, color = Color.Gray, fontSize = 13.sp)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(chat.time, color = Color.Gray, fontSize = 11.sp)
                                if (chat.unread > 0) { Spacer(Modifier.height(5.dp)); Box(Modifier.clip(CircleShape).background(Color(0xFF25D366)).padding(horizontal = 7.dp, vertical = 3.dp)) { Text(chat.unread.toString(), color = Color.White, fontSize = 11.sp) } }
                            }
                        }
                        HorizontalDivider(color = Color(0xFFF0F0F0), modifier = Modifier.padding(start = 80.dp))
                    }
                }
                1 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("الحالة — قريباً", color = Color.Gray) }
                2 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("المكالمات — قريباً", color = Color.Gray) }
                else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("إعدادات LM Line", color = Color.Gray) }
            }
        }
    }
}

@Composable
private fun ConversationScreen(name: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var backgroundUri by remember { mutableStateOf<Uri?>(null) }
    var message by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) backgroundUri = uri }
    Column(Modifier.fillMaxSize().background(Pale)) {
        Row(Modifier.fillMaxWidth().background(Green).padding(horizontal = 6.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "رجوع", tint = Color.White) }
            Box(Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = .2f)), contentAlignment = Alignment.Center) { Text(name.take(1), color = Color.White, fontWeight = FontWeight.Bold) }
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(name, color = Color.White, fontWeight = FontWeight.SemiBold)
                Text("متصل", color = Color.White.copy(alpha = .75f), fontSize = 11.sp)
            }
            IconButton(onClick = { }) { Icon(Icons.Default.VideoCall, "مكالمة فيديو", tint = Color.White) }
            IconButton(onClick = { }) { Icon(Icons.Default.Call, "اتصال", tint = Color.White) }
            IconButton(onClick = { picker.launch("image/*") }) { Icon(Icons.Default.Photo, "اختيار خلفية", tint = Color.White) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (backgroundUri != null) {
                AsyncImage(model = backgroundUri, contentDescription = "خلفية المحادثة", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Image(painter = painterResource(id = R.drawable.chat_bg), contentDescription = "الخلفية الافتراضية", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.Bottom) {
                Text("مرحباً بك في LM Line", Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = .8f)).padding(10.dp), color = Color.DarkGray, fontSize = 12.sp)
            }
        }
        Row(Modifier.fillMaxWidth().background(Color(0xFFF7F7F7)).padding(7.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { picker.launch("image/*") }) { Icon(Icons.Default.AttachFile, "إرفاق صورة", tint = Green) }
            OutlinedTextField(value = message, onValueChange = { message = it }, modifier = Modifier.weight(1f), placeholder = { Text("اكتب رسالة") }, shape = RoundedCornerShape(24.dp), singleLine = true)
            IconButton(onClick = { message = "" }, enabled = message.isNotBlank()) { Icon(Icons.Default.Send, "إرسال", tint = Green) }
        }
    }
}
