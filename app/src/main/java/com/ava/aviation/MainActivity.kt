package com.ava.aviation

import android.os.Bundle
import android.graphics.Color as NativeColor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private var appLanguage: String = "ar"
private const val API = "https://av-aviation-generator.hosenali823.workers.dev"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { AviationApp() } }
}

private data class ApiResult(val json: JSONObject? = null, val error: String? = null)
private fun request(path: String, method: String = "GET", data: JSONObject? = null, token: String? = null): ApiResult = try {
    val c = (URL(API + path).openConnection() as HttpURLConnection).apply {
        requestMethod = method; connectTimeout = 15000; readTimeout = 20000
        setRequestProperty("Accept", "application/json")
        if (data != null) { doOutput = true; setRequestProperty("Content-Type", "application/json; charset=utf-8") }
        if (!token.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $token")
    }
    if (data != null) c.outputStream.use { it.write(data.toString().toByteArray(Charsets.UTF_8)) }
    val code = c.responseCode
    val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
    c.disconnect()
    val obj = JSONObject(body)
    if (code in 200..299 && obj.optBoolean("success", true)) ApiResult(obj) else ApiResult(error = obj.optString("message", "Request failed ($code)"))
} catch (e: Exception) { ApiResult(error = e.message ?: "Network error") }

@Composable private fun AviationApp() {
    val context = LocalContext.current
    var language by remember { mutableStateOf(context.getSharedPreferences("av_settings", android.content.Context.MODE_PRIVATE).getString("language", "ar") ?: "ar") }
    SideEffect { appLanguage = language }
    var token by remember { mutableStateOf<String?>(null) }
    var username by remember { mutableStateOf("") }; var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }; var tab by remember { mutableStateOf("Home") }; var profilePage by remember { mutableStateOf("dashboard") }; var loginSuccess by remember { mutableStateOf(false) }; var showLogin by remember { mutableStateOf(false) }; var preLoginSettings by remember { mutableStateOf(false) }
    var design by remember { mutableStateOf(JSONObject()) }; var content by remember { mutableStateOf<Any>(JSONObject()) }; var menu by remember { mutableStateOf<Any>(JSONArray()) }
    val scope = rememberCoroutineScope()
    // Reference-matched AV Aviation palette. Keep the dark canvas and green brand
    // header consistent across every page; content edits must not wash out the UI.
    val primary = Color(0xFF00663D)
    val background = Color(0xFF191919)
    val secondary = Color(0xFF006B45)
    val surface = Color(0xFF303536)
    val textColor = Color.White
    val appName = design.optString("app_name").ifBlank { "AV Aviation" }
    val logoAsset = design.optString("logo_asset")
    val loginLogoSize = design.optString("login_logo_size").toFloatOrNull()?.coerceIn(48f, 140f) ?: 82f
    val loginTitleSize = design.optString("login_title_size").toFloatOrNull()?.coerceIn(18f, 40f) ?: 28f
    val loginContentPadding = design.optString("login_content_padding").toFloatOrNull()?.coerceIn(8f, 40f) ?: 24f
    val loginButtonHeight = design.optString("login_button_height").toFloatOrNull()?.coerceIn(44f, 72f) ?: 52f

    fun refresh(auth: String) { scope.launch {
        busy = true
        val d = withContext(Dispatchers.IO) { request("/api/app/design", token = auth) }
        val c = withContext(Dispatchers.IO) { request("/api/app/content", token = auth) }
        val m = withContext(Dispatchers.IO) { request("/api/app/menu", token = auth) }
        if (d.json != null) design = d.json!!
        if (c.json != null) content = c.json!!.opt("content") ?: JSONObject()
        if (m.json != null) menu = m.json!!.opt("menu") ?: JSONArray()
        error = d.error.orEmpty(); busy = false
    } }

    LaunchedEffect(Unit) {
        val publicDesign = withContext(Dispatchers.IO) { request("/api/public/design") }
        if (publicDesign.json != null) {
            design = publicDesign.json!!
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides if (language == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF9EDCC6), secondary = Color(0xFF00663D), background = Color(0xFF191919), surface = Color(0xFF303536), onSurface = Color.White, onBackground = Color.White, surfaceVariant = Color(0xFF303536))) {
        if (token == null && preLoginSettings) {
            SettingsScreen(
                language, content,
                onLanguageChange = { selected ->
                    language = selected
                    context.getSharedPreferences("av_settings", android.content.Context.MODE_PRIVATE).edit().putString("language", selected).apply()
                },
                onDone = { preLoginSettings = false }
            )
        } else if (token == null && !showLogin) {
            LandingScreen(
                appName = appName,
                logoAsset = logoAsset,
                language = language,
                content = content,
                onSettings = { preLoginSettings = true },
                onLogin = { showLogin = true }
            )
        } else if (token == null) {
            Box(Modifier.fillMaxSize().background(background), contentAlignment = Alignment.Center) {
                Column(Modifier.fillMaxWidth().padding(loginContentPadding.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(shape = RoundedCornerShape(24.dp), color = primary, modifier = Modifier.size(loginLogoSize.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            if (logoAsset.isNotBlank()) RemoteProfileImage(logoAsset, "AV Aviation logo", Modifier.size(loginLogoSize.dp))
                            else Icon(Icons.Default.Flight, null, tint = Color.White, modifier = Modifier.size((loginLogoSize * .54f).dp))
                        }
                    }
                    Spacer(Modifier.height(16.dp)); Text(appName, fontSize = loginTitleSize.sp, fontWeight = FontWeight.Bold, color = primary); Text(localized("sign_in_subtitle", "Sign in to continue"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(26.dp))
                    OutlinedTextField(username, { username = it }, Modifier.fillMaxWidth(), label = { Text(uiText(content, "username", localized("username", "Username"))) }, singleLine = true, leadingIcon = { Icon(Icons.Default.Person, null) })
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text(uiText(content, "password", localized("password", "Password"))) }, singleLine = true, visualTransformation = PasswordVisualTransformation(), leadingIcon = { Icon(Icons.Default.Lock, null) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                    if (error.isNotBlank()) { Spacer(Modifier.height(10.dp)); Text(error, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = { scope.launch { busy = true; error = ""; val r = withContext(Dispatchers.IO) { request("/api/app/login", "POST", JSONObject().put("username", username.trim()).put("password", password)) }; busy = false; if (r.json != null) { loginSuccess = true; delay(900); token = r.json!!.optString("token"); displayName = r.json!!.optJSONObject("user")?.optString("display_name").orEmpty(); password = ""; loginSuccess = false; refresh(token!!) } else error = r.error ?: "Login failed" } }, enabled = !busy && username.isNotBlank() && password.isNotBlank(), modifier = Modifier.fillMaxWidth().height(loginButtonHeight.dp), shape = RoundedCornerShape(14.dp)) { if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp) else if (loginSuccess) LottieStatusAnimation("success_animation_no_bg.json", Modifier.size(30.dp)) else Text(uiText(content, "sign_in", localized("sign_in", "Sign in")), fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.height(16.dp)); TextButton(onClick = { showLogin = false }) { Text(if (language == "ar") "العودة للرئيسية" else "Back to Home", color = Color(0xFF9EDCC6)) }
                }
            }
        } else {
            Column(Modifier.fillMaxSize().background(background)) {
                if (tab != "Home") {
                Column(Modifier.fillMaxWidth().background(primary).padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (design.optBoolean("show_header_logo", true)) {
                            Surface(color = Color.White.copy(alpha = .15f), shape = RoundedCornerShape(13.dp), modifier = Modifier.size(46.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (logoAsset.isNotBlank()) RemoteProfileImage(logoAsset, "AV Aviation logo", Modifier.size(46.dp))
                                    else Icon(Icons.Default.Flight, null, tint = Color.White)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                        }
                        Column(Modifier.weight(1f)) { Text(appName, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold); Text(uiText(content, "header_tagline", "AVIATION SERVICES"), color = Color.White.copy(alpha = .75f), fontSize = 10.sp, letterSpacing = 2.sp) }
                        if (design.optBoolean("show_refresh_button", true)) IconButton(onClick = { refresh(token!!) }, enabled = !busy) { Icon(Icons.Default.Refresh, uiText(content, "refresh_accessibility", "Refresh published data"), tint = Color.White) }
                        IconButton(onClick = { tab = "Settings" }) { Icon(Icons.Default.Settings, uiText(content, "settings_title", "Settings"), tint = Color.White) }
                        if (design.optBoolean("show_logout_button", true)) IconButton(onClick = { token = null; tab = "Home"; design = JSONObject(); content = JSONObject(); menu = JSONArray(); displayName = ""; username = ""; password = ""; error = ""; busy = false }) { Icon(Icons.Default.Logout, uiText(content, "logout_accessibility", "Sign out"), tint = Color.White) }
                    }
                    Spacer(Modifier.height(16.dp)); Text(uiText(content, "header_welcome", "Welcome") + if (displayName.isNotBlank()) ", $displayName" else "", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold); Text(uiText(content, "header_workspace_description", "Your aviation service workspace"), color = Color.White.copy(alpha = .8f), fontSize = 13.sp)
                }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (tab) {
                        "Home" -> ProfileScreen(content, displayName, username, appName, logoAsset, profilePage, { profilePage = it }, { tab = it })
                        "Services" -> DataScreen(uiText(content, "services_title", "Services"), menu, content, "services_empty", menuDisplaySetting(menu, "layout", "grid"), menuDisplaySetting(menu, "button_position", "center"), menu, "services")
                        "Family" -> DataScreen(uiText(content, "family_title", "Family"), sectionData(content, "family"), content, "family_empty", "list", "start", menu, "family")
                        "Worker" -> DataScreen(uiText(content, "worker_title", "Worker"), sectionData(content, "worker"), content, "worker_empty", "list", "start", menu, "worker")
                        "Other" -> DataScreen(uiText(content, "other_title", "Other"), sectionData(content, "other"), content, "other_empty", "list", "start", menu, "other")
                        else -> SettingsScreen(language, content, onLanguageChange = { selected -> language = selected; context.getSharedPreferences("av_settings", android.content.Context.MODE_PRIVATE).edit().putString("language", selected).apply() }, onDone = { tab = "Home" })
                    }
                }
                val allNavTabs = listOf("Home", "Services", "Family", "Worker", "Other")
                val visibleNavTabs = design.optJSONArray("nav_visibility")?.let { arr ->
                    (0 until arr.length()).map { arr.optString(it) }.filter { it in allNavTabs }.toSet()
                } ?: allNavTabs.toSet()
                val orderedNavTabs = (design.optJSONArray("nav_order")?.let { arr ->
                    (0 until arr.length()).map { arr.optString(it) }.filter { it in allNavTabs }.distinct()
                }?.takeIf { it.isNotEmpty() } ?: allNavTabs).filter { it in visibleNavTabs }.ifEmpty { listOf("Home") }
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                    tonalElevation = 4.dp,
                    modifier = Modifier.height(76.dp)
                ) {
                    orderedNavTabs.forEach { item ->
                        val icon = when (item) { "Home" -> Icons.Default.Home; "Services" -> Icons.Default.GridView; "Family" -> Icons.Default.FamilyRestroom; "Worker" -> Icons.Default.Work; else -> Icons.Default.MoreHoriz }
                        val archiveIcon = when (item) { "Home" -> "Lg"; "Services" -> "Gv"; "Family" -> "KH"; "Worker" -> "HO"; else -> null }
                        NavigationBarItem(
                            selected = tab == item,
                            onClick = { tab = item; if (item == "Home") profilePage = "dashboard" },
                            icon = {
                                if (archiveIcon != null) ArchiveReferenceIcon(
                                    archiveIcon,
                                    Modifier.size(24.dp),
                                    if (tab == item) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    icon
                                ) else Icon(icon, null)
                            },
                            label = { Text(uiText(content, "nav_" + item.lowercase(), item), maxLines = 1, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = primary,
                                selectedTextColor = primary,
                                indicatorColor = Color.Transparent,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    }
    }
}


@Composable private fun LottieStatusAnimation(assetName: String, modifier: Modifier = Modifier) {
    val composition by rememberLottieComposition(LottieCompositionSpec.Asset(assetName))
    val progress by animateLottieCompositionAsState(composition, iterations = 1)
    if (composition != null) {
        LottieAnimation(composition = composition, progress = { progress }, modifier = modifier)
    } else {
        CircularProgressIndicator(modifier = modifier, strokeWidth = 2.dp)
    }
}

@Composable private fun ArchiveReferenceIcon(
    key: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    fallback: androidx.compose.ui.graphics.vector.ImageVector
) {
    val context = LocalContext.current
    val bitmap = remember(key) {
        try {
            val json = JSONObject(context.assets.open("absher_reference_icons.json").bufferedReader().use { it.readText() })
            val encoded = json.optString(key)
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) { null }
    }
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), contentDescription = null, modifier = modifier, colorFilter = ColorFilter.tint(tint))
    } else {
        Icon(fallback, contentDescription = null, tint = tint, modifier = modifier)
    }
}


@Composable private fun LandingScreen(
    appName: String,
    logoAsset: String,
    language: String,
    content: Any,
    onSettings: () -> Unit,
    onLogin: () -> Unit
) {
    val ar = language == "ar"
    val green = Color(0xFF00663D)
    val mint = Color(0xFF9EDCC6)
    val dark = Color(0xFF191919)
    val card = Color(0xFF303536)
    val serviceNames = if (ar) listOf("إدارة الهوية الرقمية", "أبشر سفر للزوار", "خدمات التوثيق", "عرض الوثائق الرقمية", "خدمات الجوازات", "الخدمات العامة") else listOf("Manage Digital Identity", "Visitor Travel Services", "Authentication Services", "View Digital Documents", "Passport Services", "Public Services")
    val serviceIcons = listOf(Icons.Default.Person, Icons.Default.Map, Icons.Default.Fingerprint, Icons.Default.QrCode, Icons.Default.MenuBook, Icons.Default.GridView)
    LazyColumn(Modifier.fillMaxSize().background(dark)) {
        item {
            Column(Modifier.fillMaxWidth().background(green, RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)).padding(horizontal = 24.dp, vertical = 14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, if (ar) "الإعدادات" else "Settings", tint = mint, modifier = Modifier.size(34.dp)) }
                    IconButton(onClick = { }) { Icon(Icons.Default.NotificationsNone, if (ar) "الإشعارات" else "Notifications", tint = mint, modifier = Modifier.size(32.dp)) }
                }
                Spacer(Modifier.height(26.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = Color.White.copy(alpha = .12f), shape = RoundedCornerShape(50), modifier = Modifier.size(94.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            if (logoAsset.isNotBlank()) RemoteProfileImage(logoAsset, "AV Aviation logo", Modifier.fillMaxSize())
                            else Icon(Icons.Default.FlightTakeoff, null, tint = Color.White, modifier = Modifier.size(58.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(appName, color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2)
                    }
                }
                Spacer(Modifier.height(36.dp))
                Text(if (ar) "خدمات AV Aviation على مدار الساعة" else "AV Aviation Services 24/7", color = Color.White, fontSize = if (ar) 25.sp else 27.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.height(34.dp))
                Surface(color = card, shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth().height(112.dp), onClick = onLogin) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Text(if (ar) "دخول آمن إلى AV Aviation" else "Secure AV Aviation Login", color = mint, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Surface(color = mint, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().height(78.dp), onClick = onLogin) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Flight, null, tint = green, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(14.dp))
                        Text(if (ar) "تسجيل الدخول" else "Log In", color = Color(0xFF10251B), fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (ar) "عرض الكل" else "See All", color = mint, fontSize = 18.sp, modifier = Modifier.weight(1f))
                Text(if (ar) "الخدمات العامة" else "Public Services", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            }
        }
        items(3) { row ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(2) { col ->
                    val index = row * 2 + col
                    Surface(color = card, shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f).height(156.dp)) {
                        Column(Modifier.fillMaxSize().padding(15.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Icon(serviceIcons[index], null, tint = mint, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(serviceNames[index], color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(18.dp)) }
    }
}

@Composable private fun SettingsScreen(language: String, content: Any, onLanguageChange: (String) -> Unit, onDone: (() -> Unit)? = null) {
    Column(Modifier.fillMaxSize().background(Color(0xFF191919)).padding(horizontal = 32.dp, vertical = 22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            if (onDone != null) TextButton(onClick = onDone) { Text(if (language == "ar") "تم" else "Done", color = Color(0xFF9EDCC6), fontSize = 18.sp) }
        }
        Text(if (language == "ar") "التفضيلات" else "Preferences", fontSize = 18.sp, color = Color.LightGray)
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF303536))) {
            Column {
                Text(if (language == "ar") "اللغة" else "Language", modifier = Modifier.fillMaxWidth().padding(22.dp), fontSize = 22.sp, color = Color.White, textAlign = androidx.compose.ui.text.style.TextAlign.End)
                HorizontalDivider(color = Color.DarkGray)
                listOf("ar" to "العربية", "en" to "English").forEach { (code, label) ->
                    Row(Modifier.fillMaxWidth().height(72.dp).clickable { onLanguageChange(code) }.padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = language == code, onClick = { onLanguageChange(code) }, colors = RadioButtonDefaults.colors(selectedColor = Color(0xFF9EDCC6), unselectedColor = Color.LightGray))
                        Spacer(Modifier.weight(1f))
                        Text(label, fontSize = 21.sp, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable private fun ProfileScreen(content: Any, loginName: String, username: String, appName: String, logoAsset: String, page: String, onPageChange: (String) -> Unit, onNavigateTab: (String) -> Unit) {
    val root = content as? JSONObject ?: JSONObject()
    val profile = root.optJSONObject("profile") ?: JSONObject()
    val passport = root.optJSONObject("passport") ?: JSONObject()
    val resident = root.optJSONObject("resident_id") ?: JSONObject()
    val details = profile.optJSONObject("details") ?: JSONObject()
    val name = (if (appLanguage == "ar") profile.optString("name_ar").ifBlank { resident.optString("name_ar") } else profile.optString("name_en").ifBlank { resident.optString("name_en") }).ifBlank { profile.optString("name") }.ifBlank { resident.optString("name") }.ifBlank { loginName }.ifBlank { "—" }
    val idNumber = profile.optString("id_number").ifBlank { resident.optString("number") }.ifBlank { "—" }
    val photoUrl = profile.optString("profile_image_url")
    val mint = Color(0xFF9EDCC6); val green = Color(0xFF00663D); val dark = Color(0xFF191919); val card = Color(0xFF303536)
    val ar = appLanguage == "ar"
    fun value(data: JSONObject, key: String) = localizedDocumentValue(data, key).ifBlank { "—" }
    @Composable fun top(title: String) {
        Row(Modifier.fillMaxWidth().background(green).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onPageChange(if (page == "dashboard") "dashboard" else if (page == "profile") "dashboard" else "profile") }) { Icon(Icons.Default.ArrowBack, "Back", tint = mint) }
            Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium)
        }
    }
    when (page) {
        "dashboard" -> LazyColumn(
            Modifier.fillMaxSize().background(dark),
            contentPadding = PaddingValues(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            item {
                Column(Modifier.fillMaxWidth().background(green)) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 8.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (logoAsset.isNotBlank()) {
                            RemoteProfileImage(logoAsset, "AV Aviation logo", Modifier.width(92.dp).height(42.dp))
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Flight, null, tint = Color.White, modifier = Modifier.size(34.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(appName, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { onNavigateTab("Services") }) { Icon(Icons.Default.Search, "Search services", tint = mint, modifier = Modifier.size(25.dp)) }
                        IconButton(onClick = { onNavigateTab("Settings") }) { Icon(Icons.Default.Settings, "Settings", tint = mint, modifier = Modifier.size(25.dp)) }
                        IconButton(onClick = { }) { Icon(Icons.Default.NotificationsNone, "Notifications", tint = mint, modifier = Modifier.size(25.dp)) }
                    }
                    Surface(
                        color = card,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 0.dp)
                            .clickable { onPageChange("profile") },
                        shadowElevation = 3.dp
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (photoUrl.isNotBlank()) RemoteProfileImage(photoUrl, "Profile photo", Modifier.size(58.dp).clip(RoundedCornerShape(9.dp)))
                            else Surface(color = Color(0xFF45504D), shape = RoundedCornerShape(9.dp), modifier = Modifier.size(58.dp)) {
                                Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Person, null, tint = mint, modifier = Modifier.size(38.dp)) }
                            }
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(name, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text((if (ar) "رقم الهوية: " else "ID No.: ") + idNumber, color = Color(0xFFD0D2D2), fontSize = 14.sp, maxLines = 1)
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = mint, modifier = Modifier.size(22.dp))
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                }
            }
            item {
                Surface(
                    color = Color(0xFF00543B),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    shadowElevation = 2.dp
                ) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(color = mint.copy(alpha = .18f), shape = RoundedCornerShape(8.dp), modifier = Modifier.size(34.dp)) {
                                Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Chat, null, tint = mint, modifier = Modifier.size(20.dp)) }
                            }
                            Spacer(Modifier.width(11.dp))
                            Text(if (ar) "شاركنا رأيك" else "Take a Quick Survey", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            if (ar) "ساعدنا على تحسين تجربتك مع AV Aviation." else "Share your experience with AV Aviation to help us improve.",
                            color = Color(0xFFD4E5DE), fontSize = 14.sp, lineHeight = 20.sp,
                            modifier = Modifier.padding(start = 45.dp, top = 6.dp, end = 4.dp)
                        )
                        TextButton(onClick = { onNavigateTab("Other") }, modifier = Modifier.align(Alignment.End)) {
                            Text(if (ar) "ابدأ الاستبيان" else "Start Survey", color = mint, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 7.dp, bottom = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (ar) "مستنداتي الرقمية" else "My Digital Documents", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { onPageChange("profile") }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)) {
                        Text(if (ar) "عرض الكل" else "See All", color = mint, fontSize = 14.sp)
                    }
                }
            }
            item {
                Surface(
                    color = card,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable { onPageChange("resident") },
                    shadowElevation = 2.dp
                ) {
                    Column {
                        Row(
                            Modifier.fillMaxWidth().background(Color(0xFF3A3F40)).padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Badge, null, tint = mint, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(if (ar) "معاينة ملف الهوية" else "Digital Profile Preview", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Spacer(Modifier.weight(1f))
                            Icon(Icons.Default.ChevronRight, null, tint = mint)
                        }
                        if (resident.optString("image_url").isNotBlank()) {
                            RemoteProfileImage(resident.optString("image_url"), "Resident ID preview", Modifier.fillMaxWidth().height(76.dp))
                        }
                        Row(Modifier.fillMaxWidth().background(Color(0xFF303536)).padding(14.dp), verticalAlignment = Alignment.Top) {
                            Surface(color = Color(0xFF8B1734), shape = RoundedCornerShape(7.dp), modifier = Modifier.size(25.dp)) {
                                Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Close, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                if (ar) "هذه معاينة لبياناتك داخل AV Aviation وليست وثيقة حكومية." else "This is an AV Aviation profile preview, not an official government document.",
                                color = Color(0xFFE0E0E0), fontSize = 13.sp, lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().background(green).padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 13.dp)) {
                        Text(if (ar) "الوصول السريع" else "Quick Access", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { onNavigateTab("Services") }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                            Text(if (ar) "عرض الكل" else "See All", color = mint, fontSize = 14.sp)
                        }
                    }
                    Surface(color = card, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().clickable { onNavigateTab("Services") }) {
                        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DirectionsCar, null, tint = mint, modifier = Modifier.size(34.dp))
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(if (ar) "مركباتي" else "My Vehicles", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text(if (ar) "عرض التفاصيل وتجديد المستندات والإبلاغ عن الحوادث." else "View details, renew documents, report accidents, and more.", color = Color(0xFFD2D5D5), fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp))
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = mint)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    val quickTiles = listOf(
                        Triple(if (ar) "خدمات التوثيق" else "Authentication Services", Icons.Default.Fingerprint, "Services"),
                        Triple(if (ar) "سفر الزوار" else "Visitor Travel", Icons.Default.Map, "Services"),
                        Triple(if (ar) "الإبلاغ عن حادث بسيط" else "Report Minor Accident", Icons.Default.CarCrash, "Services"),
                        Triple(if (ar) "تحديث بيانات الإقامة" else "Update Resident Permit", Icons.Default.Badge, "resident")
                    )
                    quickTiles.chunked(2).forEach { group ->
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            group.forEach { item ->
                                Surface(color = card, shape = RoundedCornerShape(13.dp), modifier = Modifier.weight(1f).height(112.dp).clickable { if (item.third == "resident") onPageChange("resident") else onNavigateTab(item.third) }) {
                                    Column(Modifier.fillMaxSize().padding(13.dp), verticalArrangement = Arrangement.Center) {
                                        Icon(item.second, null, tint = mint, modifier = Modifier.size(31.dp))
                                        Spacer(Modifier.height(9.dp))
                                        Text(item.first, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp, maxLines = 2)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Surface(color = card, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().clickable { onNavigateTab("Other") }) {
                        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, null, tint = mint, modifier = Modifier.size(32.dp))
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(if (ar) "خدمات أخرى" else "Other Services", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text(if (ar) "استعرض الخدمات المتاحة." else "Explore available services.", color = Color(0xFFD2D5D5), fontSize = 13.sp)
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = mint)
                        }
                    }
                }
            }
        }
        "profile" -> LazyColumn(Modifier.fillMaxSize().background(dark), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            item { top(if (ar) "ملفي الشخصي" else "My Profile") }
            item {
                Column(Modifier.fillMaxWidth().background(green).padding(bottom = 1.dp)) {
                    Surface(color = card, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(top = 30.dp, bottom = 18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (photoUrl.isNotBlank()) RemoteProfileImage(photoUrl, "Profile photo", Modifier.size(86.dp)) else Icon(Icons.Default.Person, null, tint = mint, modifier = Modifier.size(72.dp))
                            Spacer(Modifier.height(12.dp)); Text(name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 23.sp)
                            Text((if (ar) "رقم الهوية: " else "ID No. ") + idNumber, color = Color.LightGray, fontSize = 19.sp)
                            Text(if (ar) "تفاصيلي الشخصية  ›" else "My Personal Details  ›", color = mint, fontSize = 19.sp, modifier = Modifier.clickable { onPageChange("personal") }.padding(top = 24.dp))
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    listOf((if (ar) "جواز سفري" else "My Passport") to Icons.Default.MenuBook, (if (ar) "هوية المقيم" else "My Resident ID") to Icons.Default.Badge).forEachIndexed { index, pair ->
                        Surface(color = card, shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f).height(150.dp).clickable { onPageChange(if (index == 0) "passport" else "resident") }) { Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center) { Icon(pair.second, null, tint = mint, modifier = Modifier.size(38.dp)); Spacer(Modifier.height(10.dp)); Text(pair.first, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold) } }
                    }
                }
            }
            item { ProfileMenuRow(if (ar) "تأشيرتي" else "My Visa", Icons.Default.Description) { onPageChange("visa") } }
            item { ProfileMenuRow(if (ar) "رخصة القيادة" else "My Driving License", Icons.Default.CreditCard) { onPageChange("license") } }
            item { ProfileMenuRow(if (ar) "سجلات السفر" else "My Travel Records", Icons.Default.Flight) { onPageChange("travel") } }
            item { ProfileMenuRow(if (ar) "بيانات العمل" else "Work Details", Icons.Default.Group) { onPageChange("work") } }
        }
        "passport", "resident" -> {
            val isPassport = page == "passport"; val data = if (isPassport) passport else resident
            val title = if (ar) { if (isPassport) "جواز السفر" else "هوية المقيم" } else if (isPassport) "My Passport" else "My Resident ID"
            LazyColumn(Modifier.fillMaxSize().background(dark), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item { top(title) }
                item {
                    Surface(color = card, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp)) {
                        Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) { Icon(if (isPassport) Icons.Default.MenuBook else Icons.Default.Badge, null, tint = mint, modifier = Modifier.size(38.dp)); Spacer(Modifier.width(14.dp)); Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                            HorizontalDivider(color = Color.DarkGray)
                            val fields = if (isPassport) listOf("number" to (if (ar) "رقم الجواز" else "Passport Number"), "type" to (if (ar) "النوع" else "Type"), "issue_date" to (if (ar) "تاريخ الإصدار" else "Issuing Date"), "expiry_date" to (if (ar) "تاريخ الانتهاء" else "Expiry Date"), "issuing_city" to (if (ar) "مدينة الإصدار" else "Issuing City"), "status" to (if (ar) "الحالة" else "Status")) else listOf("number" to (if (ar) "رقم الإقامة" else "Resident ID Number"), "version" to (if (ar) "الإصدار" else "ID Version"), "issue_date" to (if (ar) "تاريخ الإصدار" else "Issuing Date"), "expiry_date" to (if (ar) "تاريخ الانتهاء" else "Expiry Date"))
                            fields.forEach { (key, label) -> Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold); Text(value(data, key), color = Color.LightGray, fontSize = 18.sp) } }
                            Text(if (ar) "المعلومات المعروضة محفوظة في ملف AV Aviation." else "Information displayed is saved in your AV Aviation profile.", color = mint, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        "visa", "license", "travel", "work", "sponsor", "insurance", "hajj" -> {
            val pageTitles = mapOf(
                "visa" to (if (ar) "تأشيرتي" else "My Visa"),
                "license" to (if (ar) "رخصة القيادة" else "My Driving License"),
                "travel" to (if (ar) "سجلات السفر" else "My Travel Records"),
                "work" to (if (ar) "بيانات العمل" else "Work Details"),
                "sponsor" to (if (ar) "بيانات الكفيل" else "Sponsor Details"),
                "insurance" to (if (ar) "التأمين الصحي" else "Health Insurance"),
                "hajj" to (if (ar) "تفاصيل الحج" else "Hajj Details")
            )
            val pageData = sectionData(root, page)
            val rows = flatten(pageData)
            val title = pageTitles[page] ?: (if (ar) "التفاصيل" else "Details")
            LazyColumn(Modifier.fillMaxSize().background(dark), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                item { top(title) }
                if (rows.isEmpty()) {
                    item {
                        Surface(color = card, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(when (page) { "visa" -> Icons.Default.Description; "license" -> Icons.Default.CreditCard; "travel" -> Icons.Default.Flight; "work" -> Icons.Default.Work; "sponsor" -> Icons.Default.Business; "insurance" -> Icons.Default.HealthAndSafety; else -> Icons.Default.Mosque }, null, tint = mint, modifier = Modifier.size(34.dp))
                                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                Text(if (ar) "لم تتم إضافة معلومات بعد. يمكنك إضافة البيانات العربية والإنجليزية من المولّد." else "No information has been added yet. Add Arabic and English details in Generator.", color = Color.LightGray, fontSize = 14.sp)
                            }
                        }
                    }
                } else {
                    items(rows) { row ->
                        Surface(color = card, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(row.first, color = mint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(row.second.ifBlank { "—" }, color = Color.White, fontSize = 17.sp)
                            }
                        }
                    }
                    item {
                        Text(if (ar) "المعلومات المعروضة محفوظة في ملف AV Aviation." else "Information displayed is saved in your AV Aviation profile.", color = mint, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
                    }
                }
            }
        }
        else -> LazyColumn(Modifier.fillMaxSize().background(dark), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { top(if (ar) "تفاصيلي الشخصية" else "My Personal Details") }
            item {
                Surface(color = card, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) { if (photoUrl.isNotBlank()) RemoteProfileImage(photoUrl, "Profile photo", Modifier.size(42.dp)) else Icon(Icons.Default.PersonOutline, null, tint = mint); Spacer(Modifier.width(10.dp)); Text(if (ar) "البيانات الشخصية" else "Personal Details", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold) }
                        HorizontalDivider(color = Color.DarkGray)
                        val labels = linkedMapOf("name" to (if (ar) "الاسم" else "Name"), "birth_city" to (if (ar) "مدينة الميلاد" else "Birth City"), "birth_country" to (if (ar) "بلد الميلاد" else "Birth Country/Region"), "date_of_birth" to (if (ar) "تاريخ الميلاد" else "Date of Birth"), "marital_status" to (if (ar) "الحالة الاجتماعية" else "Marital Status"), "sponsorship_transfers" to (if (ar) "عدد نقلات الكفالة" else "No. of sponsorship transfers"), "religion" to (if (ar) "الديانة" else "Religion"), "work_permit" to (if (ar) "تصريح العمل" else "Work Permit"), "biometrics_collected" to (if (ar) "البيانات الحيوية" else "Biometrics Collected"), "travel_status" to (if (ar) "حالة السفر" else "Travel Status"))
                        labels.forEach { (key, label) -> val v = if (key == "name") name else localizedString(details, key).ifBlank { localizedDocumentValue(details, key) }.ifBlank { details.optString(key) }; Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { Text(label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold); Text(v.ifBlank { "—" }, color = Color.LightGray, fontSize = 15.sp) } }
                    }
                }
            }
            listOf(if (ar) "بيانات الكفيل" else "Sponsor Details", if (ar) "التأمين الصحي" else "Health Insurance", if (ar) "تفاصيل الحج" else "Hajj Details").forEach { label -> item { ProfileMenuRow(label, Icons.Default.Info) { onPageChange(if (label == (if (ar) "بيانات الكفيل" else "Sponsor Details")) "sponsor" else if (label == (if (ar) "التأمين الصحي" else "Health Insurance")) "insurance" else "hajj") } } }
        }
    }
}

@Composable private fun ProfileMenuRow(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(color = Color(0xFF303536), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp).clickable(onClick = onClick)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = Color(0xFF9EDCC6)); Spacer(Modifier.width(14.dp)); Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable private fun DigitalIdentityPreview(
    name: String,
    idNumber: String,
    photoUrl: String,
    nationality: String,
    companyName: String,
    companyRegistration: String,
    content: Any,
    modifier: Modifier = Modifier,
    cardColorHex: String = "",
    cornerRadius: Float = 18f,
    innerPadding: Float = 16f
) {
    Surface(
        modifier = modifier,
        color = colorFrom(cardColorHex, MaterialTheme.colorScheme.primary),
        shape = RoundedCornerShape(cornerRadius.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(innerPadding.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.VerifiedUser, null, tint = Color.White, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(companyName.ifBlank { "AV AVIATION" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(uiText(content, "digital_profile_subtitle", if (appLanguage == "ar") "ملف رقمي • نموذج" else "DIGITAL PROFILE • SAMPLE"), color = Color.White.copy(alpha = .78f), fontSize = 9.sp)
                }
                Icon(Icons.Default.Badge, null, tint = Color.White.copy(alpha = .9f), modifier = Modifier.size(28.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = Color.White.copy(alpha = .16f), shape = RoundedCornerShape(12.dp), modifier = Modifier.size(72.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        if (photoUrl.isNotBlank()) RemoteProfileImage(photoUrl, "Profile photo", Modifier.size(72.dp))
                        else Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(42.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(uiText(content, "digital_id_name_label", if (appLanguage == "ar") "الاسم" else "NAME"), color = Color.White.copy(alpha = .72f), fontSize = 9.sp)
                    Text(name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(uiText(content, "digital_id_number_label", if (appLanguage == "ar") "رقم الهوية" else "ID NUMBER"), color = Color.White.copy(alpha = .72f), fontSize = 9.sp)
                    Text(idNumber, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
            if (nationality.isNotBlank()) {
                Divider(color = Color.White.copy(alpha = .25f))
                Text(uiText(content, "digital_id_nationality_label", if (appLanguage == "ar") "الجنسية" else "NATIONALITY"), color = Color.White.copy(alpha = .72f), fontSize = 9.sp)
                Text(nationality, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
            if (companyRegistration.isNotBlank()) {
                Divider(color = Color.White.copy(alpha = .25f))
                Text(uiText(content, "company_registration_label", if (appLanguage == "ar") "رقم تسجيل الشركة" else "COMPANY REGISTRATION NUMBER"), color = Color.White.copy(alpha = .72f), fontSize = 9.sp)
                Text(companyRegistration, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
            Text(uiText(content, "digital_id_sample_notice", if (appLanguage == "ar") "معاينة تجريبية — ليست وثيقة حكومية رسمية" else "SAMPLE PREVIEW — NOT AN OFFICIAL ID"), color = Color.White.copy(alpha = .72f), fontSize = 8.sp)
        }
    }
}

@Composable private fun DocumentProfileCard(
    title: String,
    data: JSONObject,
    content: Any,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    showImage: Boolean = false,
    cardColorHex: String = "",
    headerColorHex: String = "",
    textColorHex: String = "",
    cornerRadius: Float = 18f,
    innerPadding: Float = 15f,
    cardWidth: Float = 1f,
    fieldColumns: Int = 2,
    imageHeight: Float = 220f,
    rowSpacing: Float = 14f,
    columnSpacing: Float = 12f,
    labelValueSpacing: Float = 3f,
    cardAlignment: Alignment.Horizontal = Alignment.Start,
    fieldAlignment: Alignment.Horizontal = Alignment.Start
) {
    val documentTextColor = colorFrom(textColorHex, MaterialTheme.colorScheme.onSurface)
    val imageUrl = if (showImage) data.optString("image_url") else ""
    val fields = listOf(
        "number" to uiText(content, "document_number", "Number"),
        "name" to uiText(content, "document_name", "Name"),
        "issue_date" to uiText(content, "document_issue_date", "Issue date"),
        "expiry_date" to uiText(content, "document_expiry_date", "Expiry date"),
        "nationality" to uiText(content, "document_nationality", "Nationality")
    ).mapNotNull { (key, label) ->
        localizedDocumentValue(data, key).takeIf { it.isNotBlank() }?.let { label to it }
    }
    Surface(
        color = colorFrom(cardColorHex, MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(cornerRadius.dp),
        modifier = Modifier.fillMaxWidth().wrapContentWidth(cardAlignment).fillMaxWidth(cardWidth),
        shadowElevation = 2.dp
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().background(colorFrom(headerColorHex, MaterialTheme.colorScheme.primary)).padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = Color.White.copy(alpha = .16f), shape = RoundedCornerShape(12.dp), modifier = Modifier.size(42.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = Color.White, modifier = Modifier.size(23.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        if (fields.isEmpty()) uiText(content, "document_not_added", "No information has been added yet.")
                        else uiText(content, "document_information", "Document information"),
                        color = Color.White.copy(alpha = .78f),
                        fontSize = 11.sp
                    )
                }
                Icon(Icons.Default.ChevronRight, null, tint = Color.White.copy(alpha = .85f))
            }
            if (imageUrl.isNotBlank()) {
                RemoteProfileImage(
                    imageUrl,
                    "Resident ID image",
                    Modifier.fillMaxWidth().heightIn(min = 80.dp, max = imageHeight.dp).padding(horizontal = 15.dp, vertical = 12.dp)
                )
            }
            if (fields.isEmpty()) {
                Text(
                    uiText(content, "document_not_added", "No information has been added yet."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                Column(Modifier.fillMaxWidth().padding(innerPadding.dp), verticalArrangement = Arrangement.spacedBy(rowSpacing.dp)) {
                    fields.chunked(fieldColumns).forEach { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(columnSpacing.dp)) {
                            pair.forEach { (label, value) ->
                                Column(Modifier.weight(1f / fieldColumns), horizontalAlignment = fieldAlignment) {
                                    Text(label, color = documentTextColor.copy(alpha = .72f), fontSize = 10.sp)
                                    Spacer(Modifier.height(labelValueSpacing.dp))
                                    Text(value, color = documentTextColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (pair.size < fieldColumns) Spacer(Modifier.weight((fieldColumns - pair.size).toFloat() / fieldColumns))
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun ProfileInfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String, cardColor: Color = MaterialTheme.colorScheme.surface, cornerRadius: Float = 14f, innerPadding: Float = 14f, fieldAlignment: Alignment.Horizontal = Alignment.Start, showIcon: Boolean = true) {
    Surface(color = cardColor, shape = RoundedCornerShape(cornerRadius.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(innerPadding.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showIcon) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f), horizontalAlignment = fieldAlignment) {
                Text(title, color = Color.Gray, fontSize = 11.sp)
                Text(value.ifBlank { "—" }, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            }
        }
    }
}

@Composable private fun RemoteProfileImage(url: String, description: String, modifier: Modifier = Modifier) {
    var bitmap by remember(url) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url) {
        bitmap = withContext(Dispatchers.IO) {
            try { URL(url).openStream().use { BitmapFactory.decodeStream(it) } } catch (_: Exception) { null }
        }
        failed = bitmap == null
    }
    if (bitmap != null) {
        Image(bitmap!!.asImageBitmap(), contentDescription = description, modifier = modifier, contentScale = ContentScale.Crop)
    } else {
        Surface(modifier = modifier, color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(14.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(if (failed) Icons.Default.BrokenImage else Icons.Default.Image, description, tint = Color.Gray, modifier = Modifier.size(42.dp))
            }
        }
    }
}

@Composable private fun HomeScreen(name: String, menu: Any, content: Any, error: String) {
    val services = flatten(menu); val updates = flatten(content)
    var selectedService by remember { mutableStateOf<Pair<String, String>?>(null) }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(20.dp)) { Text(uiText(content, "home_welcome_prefix", "Welcome to"), color = Color.White.copy(alpha = .8f)); Text(name, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(6.dp)); Text(uiText(content, "home_welcome_description", "Access your available aviation services in one place."), color = Color.White.copy(alpha = .9f), fontSize = 13.sp) } } }
        if (error.isNotBlank()) item { Text(error, color = MaterialTheme.colorScheme.error) }
        item { Text(uiText(content, "home_services_heading", "Quick services"), fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        if (services.isEmpty()) {
            item { InfoCard(uiText(content, "services_empty_title", "No services published"), uiText(content, "services_empty", "Add menu items in Generator and publish them.")) }
        } else {
            services.take(30).chunked(2).forEach { pair ->
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ServiceGridCard(pair[0].first, pair[0].second, Modifier.weight(1f), menuIconKey(menu, pair[0].first), iconImageUrl = menuItemValue(menu, pair[0].first, "icon_url")) { selectedService = pair[0] }
                        if (pair.size > 1) {
                            ServiceGridCard(pair[1].first, pair[1].second, Modifier.weight(1f), menuIconKey(menu, pair[1].first), iconImageUrl = menuItemValue(menu, pair[1].first, "icon_url")) { selectedService = pair[1] }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        if (updates.isNotEmpty()) { item { Text(uiText(content, "home_updates_heading", "Published information"), fontWeight = FontWeight.Bold, fontSize = 18.sp) }; items(updates.take(20)) { InfoCard(it.first, it.second) } }
    }
    selectedService?.let { service ->
        AlertDialog(onDismissRequest = { selectedService = null },
            title = { Text(service.first) },
            text = { Text(service.second.ifBlank { uiText(content, "service_details_empty", "No additional information is available.") }) },
            confirmButton = { TextButton(onClick = { selectedService = null }) { Text(uiText(content, "Close", "Close")) } })
    }
}
@Composable private fun DataScreen(title: String, data: Any, content: Any, emptyKey: String, layout: String = "auto", buttonPosition: String = "center", styleData: Any = data, pageKey: String = "services") {
    val rows = flatten(data)
    val pageLayout = pageSetting(styleData, pageKey, "layout", layout)
    val pagePosition = pageSetting(styleData, pageKey, "button_position", buttonPosition)
    val pageBackground = pageSetting(styleData, pageKey, "background_color", "")
    val pageHeaderColor = pageSetting(styleData, pageKey, "header_color", "")
    val pageButtonColor = pageSetting(styleData, pageKey, "button_color", "")
    val pageTextColor = pageSetting(styleData, pageKey, "text_color", "")
    val pageCardColor = pageSetting(styleData, pageKey, "card_color", "")
    val pageButtonSize = pageSetting(styleData, pageKey, "button_size", "medium")
    var selected by remember { mutableStateOf<Pair<String, String>?>(null) }
    val gridMode = pageLayout.equals("grid", true) || (pageLayout == "auto" && emptyKey == "services_empty")
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(colorFrom(pageBackground, MaterialTheme.colorScheme.background)),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                title,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = colorFrom(pageHeaderColor, MaterialTheme.colorScheme.onBackground),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (rows.isEmpty()) {
            item {
                InfoCard(
                    uiText(content, "empty_state_title", "Nothing to show yet"),
                    uiText(content, emptyKey, "No published items yet. Add content in Generator.")
                )
            }
        } else if (gridMode) {
            rows.take(60).chunked(2).forEach { pair ->
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ServiceGridCard(
                            pair[0].first, pair[0].second, Modifier.weight(1f),
                            menuIconKey(data, pair[0].first), pagePosition,
                            menuItemValue(data, pair[0].first, "button_color").ifBlank { pageButtonColor },
                            menuItemValue(data, pair[0].first, "text_color").ifBlank { pageTextColor },
                            menuItemValue(data, pair[0].first, "button_size").ifBlank { pageButtonSize },
                            menuItemValue(data, pair[0].first, "icon_url")
                        ) { selected = pair[0] }
                        if (pair.size > 1) {
                            ServiceGridCard(
                                pair[1].first, pair[1].second, Modifier.weight(1f),
                                menuIconKey(data, pair[1].first), pagePosition,
                                menuItemValue(data, pair[1].first, "button_color").ifBlank { pageButtonColor },
                                menuItemValue(data, pair[1].first, "text_color").ifBlank { pageTextColor },
                                menuItemValue(data, pair[1].first, "button_size").ifBlank { pageButtonSize },
                                menuItemValue(data, pair[1].first, "icon_url")
                            ) { selected = pair[1] }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            items(rows) { row ->
                Surface(
                    onClick = { selected = row },
                    color = colorFrom(pageCardColor, MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                    shadowElevation = 1.dp
                ) {
                    Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Description, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(row.first, fontWeight = FontWeight.SemiBold)
                            if (row.second.isNotBlank()) {
                                Text(row.second, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 2)
                            }
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    selected?.let { row ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(row.first) },
            text = { Text(row.second.ifBlank { uiText(content, "service_details_empty", "No additional information is available.") }) },
            confirmButton = { TextButton(onClick = { selected = null }) { Text(uiText(content, "Close", "Close")) } }
        )
    }
}
private fun pageSetting(data: Any, pageKey: String, key: String, fallback: String): String {
    val root = data as? JSONObject ?: return fallback
    return root.optJSONObject("page_settings")?.optJSONObject(pageKey)?.optString(key)?.takeIf { !it.isNullOrBlank() } ?: fallback
}
private fun menuDisplaySetting(data: Any, key: String, fallback: String): String {
    val root = data as? JSONObject ?: return fallback
    return root.optString(key).ifBlank { fallback }.lowercase()
}
private fun menuItemValue(data: Any, title: String, key: String): String {
    val root = data as? JSONObject ?: return ""
    val arrays = listOf("items_en", "items_ar", "items").mapNotNull { root.optJSONArray(it) }
    for (array in arrays) for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        val itemTitle = localizedString(item, "title").ifBlank { localizedString(item, "name") }
        if (itemTitle == title) return item.optString(key)
    }
    return ""
}
private fun menuIconKey(data: Any, title: String): String {
    val root = data as? JSONObject ?: return "auto"
    val arrays = listOf("items_en", "items_ar", "items").mapNotNull { root.optJSONArray(it) }
    for (array in arrays) for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        val itemTitle = localizedString(item, "title").ifBlank { localizedString(item, "name") }
        if (itemTitle == title) return item.optString("icon_key", "auto")
    }
    return "auto"
}
private fun serviceIconFor(title: String, iconKey: String = "auto"): androidx.compose.ui.graphics.vector.ImageVector {
    val key = iconKey.lowercase().trim()
    if (key != "auto") return when (key) {
        "person" -> Icons.Default.Person
        "passport" -> Icons.Default.MenuBook
        "id" -> Icons.Default.Badge
        "document" -> Icons.Default.Description
        "bell" -> Icons.Default.Notifications
        "settings" -> Icons.Default.Settings
        "news" -> Icons.Default.Article
        "grid" -> Icons.Default.GridView
        "flight" -> Icons.Default.FlightTakeoff
        else -> Icons.Default.FlightTakeoff
    }
    val label = title.lowercase()
    return when {
        "passport" in label || "جواز" in label -> Icons.Default.MenuBook
        "profile" in label || "personal" in label || "حساب" in label -> Icons.Default.Person
        "notification" in label || "تنبيه" in label -> Icons.Default.Notifications
        "document" in label || "resident" in label || "id" in label || "هوية" in label -> Icons.Default.Badge
        "service" in label || "خدمات" in label -> Icons.Default.GridView
        "setting" in label || "إعداد" in label -> Icons.Default.Settings
        "update" in label || "news" in label || "تحديث" in label -> Icons.Default.Article
        else -> Icons.Default.FlightTakeoff
    }
}

@Composable private fun ServiceGridCard(title: String, subtitle: String, modifier: Modifier = Modifier, iconKey: String = "auto", buttonPosition: String = "center", buttonColorHex: String = "", textColorHex: String = "", buttonSize: String = "medium", iconImageUrl: String = "", onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = colorFrom(buttonColorHex, MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 1.dp,
        modifier = modifier.heightIn(min = when (buttonSize.lowercase()) { "small" -> 88.dp; "large" -> 168.dp; else -> 126.dp })
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalAlignment = when (buttonPosition.lowercase()) { "start", "left" -> Alignment.Start; "end", "right" -> Alignment.End; else -> Alignment.CenterHorizontally },
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = colorFrom(buttonColorHex, MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (iconImageUrl.isNotBlank()) RemoteProfileImage(iconImageUrl, "$title icon", Modifier.fillMaxSize())
                    else Icon(serviceIconFor(title, iconKey), null, tint = colorFrom(textColorHex, MaterialTheme.colorScheme.primary), modifier = Modifier.size(when (buttonSize.lowercase()) { "small" -> 20.dp; "large" -> 32.dp; else -> 25.dp }))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = when (buttonSize.lowercase()) { "small" -> 11.sp; "large" -> 16.sp; else -> 13.sp }, color = colorFrom(textColorHex, MaterialTheme.colorScheme.onSurface), maxLines = 2)
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(subtitle, fontSize = 10.sp, color = colorFrom(textColorHex, MaterialTheme.colorScheme.onSurfaceVariant), maxLines = 2)
            }
        }
    }
}
@Composable private fun ServiceCard(title: String, subtitle: String, onClick: () -> Unit) {
    Surface(onClick = onClick, color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(15.dp), shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.FlightTakeoff, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(13.dp)); Column { Text(title, fontWeight = FontWeight.SemiBold); if (subtitle.isNotBlank()) Text(subtitle, fontSize = 12.sp, color = Color.Gray) }; Spacer(Modifier.weight(1f)); Icon(Icons.Default.ChevronRight, null, tint = Color.Gray) } }
}
@Composable private fun InfoCard(title: String, body: String) { Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(15.dp)) { Text(title, fontWeight = FontWeight.SemiBold); if (body.isNotBlank()) { Spacer(Modifier.height(4.dp)); Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp) } } } }
private fun localizedString(obj: JSONObject, key: String): String {
    val preferred = if (appLanguage == "ar") "${key}_ar" else "${key}_en"
    val alternate = if (appLanguage == "ar") "${key}_en" else "${key}_ar"
    return obj.optString(preferred).ifBlank { obj.optString(key) }.ifBlank { obj.optString(alternate) }
}
private fun flatten(value: Any?): List<Pair<String,String>> {
    val out = mutableListOf<Pair<String,String>>()
    when (value) {
        is JSONObject -> {
            val localizedItems = value.optJSONArray(if (appLanguage == "ar") "items_ar" else "items_en")
                ?: value.optJSONArray("items")
            if (localizedItems != null) return flatten(localizedItems)
            val localizedSections = value.optJSONObject(if (appLanguage == "ar") "sections_ar" else "sections_en")
            if (localizedSections != null) return flatten(localizedSections)
            val it = value.keys()
            while (it.hasNext()) {
                val k = it.next()
                if (k in setOf("ui", "ui_ar", "ui_en", "sections_ar", "sections_en", "items_ar", "items_en", "profile", "passport", "resident_id", "company")) continue
                if (k.endsWith("_ar") || k.endsWith("_en")) continue
                val v = value.opt(k)
                if (v is JSONObject || v is JSONArray) out.addAll(flatten(v))
                else if (v != null && v != JSONObject.NULL) {
                    val label = localizedString(value, k)
                    out += (if (label.isBlank()) human(k) else label) to v.toString()
                }
            }
        }
        is JSONArray -> for (i in 0 until value.length()) {
            val v = value.opt(i)
            if (v is JSONObject) {
                if (!v.optBoolean("visible", true)) continue
                val t = localizedString(v, "label").ifBlank { localizedString(v, "title") }.ifBlank { localizedString(v, "name") }.ifBlank { "Item ${i+1}" }
                val d = localizedString(v, "value").ifBlank { localizedString(v, "description") }.ifBlank { localizedString(v, "subtitle") }.ifBlank { localizedString(v, "text") }
                out += t to d
            } else if (v != null && v != JSONObject.NULL) out += "Item ${i+1}" to v.toString()
        }
    }
    return out
}
private fun localizedDocumentValue(data: JSONObject, key: String): String {
    val localizedKey = if (appLanguage == "ar") "${key}_ar" else "${key}_en"
    return data.optString(localizedKey).ifBlank { data.optString(key) }
}
private fun uiText(data: Any?, key: String, fallback: String): String {
    val root = data as? JSONObject ?: JSONObject()
    val localizedUi = root.optJSONObject(if (appLanguage == "ar") "ui_ar" else "ui_en")
    val genericUi = root.optJSONObject("ui")
    val arabicDefault = if (appLanguage == "ar") localized(key, "") else ""
    val value = localizedUi?.optString(key)?.takeIf { !it.isNullOrBlank() }
        ?: arabicDefault.takeIf { it.isNotBlank() }
        ?: genericUi?.optString(key)?.takeIf { !it.isNullOrBlank() }
        ?: root.optString(key).takeIf { it.isNotBlank() }
    return value ?: fallback
}
private fun localized(key: String, fallback: String): String {
    if (appLanguage != "ar") return fallback
    return mapOf(
        "sign_in_subtitle" to "سجّل الدخول للمتابعة", "username" to "اسم المستخدم", "password" to "كلمة المرور",
        "sign_in" to "تسجيل الدخول", "independent_app" to "تطبيق AV Aviation مستقل",
        "settings_title" to "الإعدادات", "language_title" to "اللغة",
        "language_note" to "يتم حفظ اللغة المختارة على هذا الجهاز.",
        "Home" to "الرئيسية", "Services" to "الخدمات", "Updates" to "التحديثات",
        "Profile" to "الملف الشخصي", "Settings" to "الإعدادات",
        "nav_home" to "الرئيسية", "nav_services" to "الخدمات",
        "nav_family" to "العائلة", "nav_worker" to "العمال", "nav_other" to "أخرى",
        "services_title" to "الخدمات", "updates_title" to "المعلومات المنشورة",
        "profile_title" to "الملف الشخصي", "profile_display_name" to "الاسم الكامل",
        "profile_id_number" to "رقم الهوية", "profile_username" to "اسم المستخدم",
        "profile_passport_title" to "جواز سفري", "profile_resident_id_title" to "هوية مقيم الخاصة بي",
        "document_number" to "الرقم", "document_name" to "الاسم",
        "document_issue_date" to "تاريخ الإصدار", "document_expiry_date" to "تاريخ الانتهاء",
        "document_nationality" to "الجنسية", "document_not_added" to "لم تتم إضافة معلومات بعد.",
        "profile_details_heading" to "المعلومات الشخصية", "profile_view_digital_id" to "عرض الهوية الرقمية",
        "profile_digital_id" to "الهوية الرقمية", "profile_digital_id_missing" to "لم تتم إضافة صورة الهوية الرقمية.",
        "refresh_accessibility" to "تحديث البيانات", "logout_accessibility" to "تسجيل الخروج",
        "header_welcome" to "مرحباً", "header_workspace_description" to "مساحة خدمات الطيران الخاصة بك",
        "header_tagline" to "خدمات الطيران", "home_welcome_prefix" to "مرحباً بك في",
        "home_welcome_description" to "يمكنك الوصول إلى خدمات الطيران المتاحة في مكان واحد.",
        "home_services_heading" to "الخدمات السريعة", "home_updates_heading" to "المعلومات المنشورة",
        "services_empty_title" to "لا توجد خدمات منشورة", "services_empty" to "أضف عناصر القائمة من المولّد ثم انشرها.",
        "updates_empty" to "لا توجد عناصر منشورة حالياً.", "Close" to "إغلاق"
    )[key] ?: fallback
}
private fun sectionData(data: Any, key: String): Any {
    val root = data as? JSONObject ?: return JSONObject()
    val suffix = if (appLanguage == "ar") "_ar" else "_en"
    return root.opt(key + suffix)
        ?: root.optJSONObject(if (appLanguage == "ar") "sections_ar" else "sections_en")?.opt(key)
        ?: root.optJSONObject("sections")?.opt(key + suffix)
        ?: root.optJSONObject("sections")?.opt(key)
        ?: root.optJSONObject("pages")?.opt(key + suffix)
        ?: root.optJSONObject("pages")?.opt(key)
        ?: root.opt(key)
        ?: JSONObject()
}
private fun human(s: String) = s.replace('_', ' ').replaceFirstChar { it.uppercase() }
private fun colorFrom(s: String, fallback: Color): Color = try { Color(NativeColor.parseColor(if (s.startsWith("#")) s else "#$s")) } catch (_: Exception) { fallback }