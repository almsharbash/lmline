package com.lmline.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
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
private data class Chat(val id: String, val name: String, val preview: String, val time: String, val unread: Int = 0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LMLineTheme {
                val repository = remember {
                    RoomLocalMessageRepository(LMLineDatabase.getInstance(this@MainActivity).messageDao())
                }
                LmlineApp(repository)
            }
        }
    }
}

@Composable
private fun LmlineApp(repository: LocalMessageRepository) {
    var selected by remember { mutableStateOf<Chat?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    val chats = remember {
        listOf(
            Chat("chat_ahmad", "أحمد", "أهلاً، كيف حالك؟", "10:42", 2),
            Chat("chat_family", "العائلة", "سارة: وصلت الآن", "09:18", 4),
            Chat("chat_mohammad", "محمد", "تم إرسال الصورة", "أمس"),
            Chat("chat_work", "فريق العمل", "موعدنا غداً إن شاء الله", "أمس")
        )
    }
    val filteredChats = remember(chats, searchQuery) {
        if (searchQuery.isBlank()) chats
        else chats.filter {
            it.name.contains(searchQuery.trim(), ignoreCase = true) ||
                it.preview.contains(searchQuery.trim(), ignoreCase = true)
        }
    }

    if (selected != null) {
        ConversationScreen(
            chatId = selected!!.id,
            name = selected!!.name,
            availableChats = chats.map { ConversationTarget(it.id, it.name) },
            repository = repository,
            onBack = { selected = null }
        )
    } else {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            Row(
                Modifier.fillMaxWidth().background(BrandBlue).padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Lmline", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("تواصل أقرب، أينما كنت", color = Color.White.copy(alpha = .82f), fontSize = 12.sp)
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
                        Modifier.weight(1f).clickable {
                            tab = index
                            searchQuery = ""
                        }.padding(vertical = 11.dp),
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
                0 -> {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        placeholder = { Text("ابحث عن محادثة أو رسالة") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "بحث") },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "مسح البحث")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(28.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = LMLinePalette.surfaceVariant,
                            focusedContainerColor = LMLinePalette.surface
                        )
                    )
                    if (filteredChats.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("لا توجد محادثات مطابقة", color = LMLinePalette.textSecondary)
                        }
                    } else {
                        LazyColumn {
                            items(filteredChats, key = { it.id }) { chat ->
                                ConversationListItem(
                                    name = chat.name,
                                    preview = chat.preview,
                                    time = chat.time,
                                    unread = chat.unread,
                                    onClick = { selected = chat }
                                )
                            }
                        }
                    }
                }
                1 -> CenterLabel("الحالة — لم تُفعّل بعد")
                2 -> CenterLabel("المكالمات — لم تُفعّل بعد")
                else -> CenterLabel("إعدادات Lmline — قيد التنفيذ")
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
