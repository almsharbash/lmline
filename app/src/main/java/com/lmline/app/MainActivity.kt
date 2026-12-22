package com.lmline.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val BrandBlue = LMLinePalette.primary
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
        ConversationScreen(
            name = selected!!,
            repository = repository,
            onBack = { selected = null }
        )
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
                        Text(
                            label,
                            color = Color.White,
                            fontWeight = if (tab == index) FontWeight.Bold else FontWeight.Normal
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier.width(42.dp).height(3.dp)
                                .background(if (tab == index) Color.White else Color.Transparent)
                        )
                    }
                }
            }
            when (tab) {
                0 -> LazyColumn {
                    item {
                        Text(
                            "بحث في المحادثات",
                            Modifier.fillMaxWidth().padding(16.dp),
                            color = LMLinePalette.textSecondary
                        )
                    }
                    items(chats) { chat ->
                        ConversationListItem(
                            name = chat.name,
                            preview = chat.preview,
                            time = chat.time,
                            unread = chat.unread,
                            onClick = { selected = chat.name }
                        )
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
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(value, color = LMLinePalette.textSecondary)
    }
}
