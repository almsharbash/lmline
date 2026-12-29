package com.lmline.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AuthScreen(onBack: () -> Unit) {
    val apiBaseUrl = BuildConfig.API_BASE_URL.trim()
    val serverConfigured = apiBaseUrl.isNotBlank()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var isRegister by remember { mutableStateOf(false) }
    var identifier by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var success by remember { mutableStateOf(false) }
    var storedSession by remember { mutableStateOf(false) }
    var sessionActionBusy by remember { mutableStateOf(false) }
    var sessionNotice by remember { mutableStateOf<String?>(null) }
    var restoredProfile by remember { mutableStateOf<AuthProfile?>(null) }
    var profileLoading by remember { mutableStateOf(false) }

    LaunchedEffect(context, serverConfigured) {
        val store = EncryptedAuthTokenStore(context)
        val hasSession = withContext(Dispatchers.IO) {
            runCatching { store.read() != null }.getOrDefault(false)
        }
        storedSession = hasSession
        if (hasSession && serverConfigured) {
            profileLoading = true
            val profile = withContext(Dispatchers.IO) {
                runCatching {
                    AuthSessionManager(LmlineAuthApi(apiBaseUrl), store).currentProfile()
                }.getOrNull()
            }
            restoredProfile = profile
            profileLoading = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                Text("رجوع")
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Lmline", color = LMLinePalette.primary, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text("حسابك، واتصالك الآمن", color = LMLinePalette.textSecondary, fontSize = 14.sp)
        Spacer(Modifier.height(24.dp))
        if (storedSession) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = LMLinePalette.surfaceVariant)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("جلسة الحساب", fontWeight = FontWeight.Bold)
                    when {
                        profileLoading -> Text("جارٍ التحقق من الحساب...", color = LMLinePalette.textSecondary, fontSize = 12.sp)
                        restoredProfile != null -> {
                            val profile = restoredProfile!!
                            Text(
                                profile.displayName?.takeIf { it.isNotBlank() }
                                    ?: profile.username?.let { "@$it" }
                                    ?: "حساب Lmline",
                                fontWeight = FontWeight.SemiBold
                            )
                            profile.username?.let { Text("@$it", color = LMLinePalette.textSecondary, fontSize = 12.sp) }
                            Text("تم التحقق من الجلسة عبر الخادم.", color = LMLinePalette.primary, fontSize = 12.sp)
                        }
                        serverConfigured -> Text(
                            "تعذر التحقق من الجلسة حالياً. تحقق من اتصال الإنترنت ثم أعد المحاولة.",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp
                        )
                        else -> Text(
                            "رموز الجلسة محفوظة بصورة مشفّرة. لم نتحقق من صلاحيتها عبر الخادم بعد.",
                            color = LMLinePalette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    sessionNotice?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        enabled = !sessionActionBusy,
                        onClick = {
                            sessionActionBusy = true
                            sessionNotice = null
                            scope.launch {
                                val cleared = withContext(Dispatchers.IO) {
                                    runCatching {
                                        if (serverConfigured) {
                                            AuthSessionManager(
                                                LmlineAuthApi(apiBaseUrl),
                                                EncryptedAuthTokenStore(context)
                                            ).logout()
                                        } else {
                                            EncryptedAuthTokenStore(context).clear()
                                        }
                                        true
                                    }.getOrDefault(false)
                                }
                                sessionActionBusy = false
                                if (cleared) {
                                    storedSession = false
                                    restoredProfile = null
                                    message = null
                                    password = ""
                                } else {
                                    sessionNotice = "تعذر مسح الجلسة المحلية. حاول مجدداً."
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (sessionActionBusy) "جارٍ تسجيل الخروج..." else "تسجيل الخروج من هذا الجهاز")
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { isRegister = false; message = null },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!isRegister) LMLinePalette.primary else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (!isRegister) Color.White else MaterialTheme.colorScheme.onSurface
                )
            ) { Text("تسجيل الدخول") }
            Button(
                onClick = { isRegister = true; message = null },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRegister) LMLinePalette.primary else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (isRegister) Color.White else MaterialTheme.colorScheme.onSurface
                )
            ) { Text("إنشاء حساب") }
        }
        Spacer(Modifier.height(18.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f))
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp)) {
                if (isRegister) {
                    Text("إنشاء حساب Lmline", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(value = displayName, onValueChange = { displayName = it; message = null },
                        modifier = Modifier.fillMaxWidth(), label = { Text("الاسم الظاهر") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = email, onValueChange = { email = it.trim(); message = null },
                        modifier = Modifier.fillMaxWidth(), label = { Text("البريد الإلكتروني") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = username, onValueChange = { username = it; message = null },
                        modifier = Modifier.fillMaxWidth(), label = { Text("معرّف المستخدم") }, singleLine = true)
                } else {
                    Text("مرحباً بعودتك", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(value = identifier, onValueChange = { identifier = it; message = null },
                        modifier = Modifier.fillMaxWidth(), label = { Text("البريد أو معرّف المستخدم") }, singleLine = true)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = password, onValueChange = { password = it; message = null },
                    modifier = Modifier.fillMaxWidth(), label = { Text("كلمة المرور") },
                    singleLine = true, visualTransformation = PasswordVisualTransformation())
                Spacer(Modifier.height(16.dp))
                if (!serverConfigured) {
                    Text(
                        "التسجيل عبر الإنترنت غير متاح بعد. لم يتم نشر خادم Lmline العام الآمن، لذلك أبقينا الإرسال معطلاً بدلاً من توجيه بياناتك إلى عنوان تجريبي.",
                        color = MaterialTheme.colorScheme.error, fontSize = 13.sp
                    )
                }
                message?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = if (success) LMLinePalette.primary else MaterialTheme.colorScheme.error, fontSize = 13.sp)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (!serverConfigured || busy) return@Button
                        busy = true
                        message = null
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    val manager = AuthSessionManager(
                                        LmlineAuthApi(apiBaseUrl),
                                        EncryptedAuthTokenStore(context)
                                    )
                                    if (isRegister) manager.register(email, username, password, displayName)
                                    else manager.login(identifier, password)
                                }
                            }
                            busy = false
                            result.onSuccess { account ->
                                success = true
                                val label = account.profile.displayName ?: account.profile.username.orEmpty()
                                message = "تم تسجيل الدخول بنجاح. أهلاً " + label + "."
                                storedSession = true
                                restoredProfile = account.profile
                            }.onFailure { error ->
                                success = false
                                message = (error as? ApiException)?.message ?: "تعذر إكمال الطلب. تحقق من البيانات وحاول مجدداً."
                            }
                        }
                    },
                    enabled = serverConfigured && !busy && password.isNotBlank() &&
                        (if (isRegister) email.isNotBlank() && username.isNotBlank() && displayName.isNotBlank()
                        else identifier.isNotBlank()),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = LMLinePalette.primary)
                ) {
                    if (busy) CircularProgressIndicator(color = Color.White, modifier = Modifier.height(20.dp))
                    else Text(if (isRegister) "إنشاء الحساب" else "تسجيل الدخول", color = Color.White)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = LMLinePalette.primary)
            Text("حفظ رموز الجلسة مشفّرة باستخدام Android Keystore", fontSize = 12.sp, color = LMLinePalette.textSecondary)
        }
        Spacer(Modifier.height(10.dp))
        Text("لا نطلب رقم هاتف أو رمز SMS في هذه المرحلة.", fontSize = 12.sp, color = LMLinePalette.textSecondary)
    }
}
