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
    var error by remember { mutableStateOf("") }; var tab by remember { mutableStateOf("Home") }; var loginSuccess by remember { mutableStateOf(false) }; var showLogin by remember { mutableStateOf(false) }; var preLoginSettings by remember { mutableStateOf(false) }
    var design by remember { mutableStateOf(JSONObject()) }; var content by remember { mutableStateOf<Any>(JSONObject()) }; var menu by remember { mutableStateOf<Any>(JSONArray()) }
    val scope = rememberCoroutineScope()
    val primary = remember(design) {
        val configured = design.optString("primary_color")
        val migrated = if (configured.equals("#1565C0", true) || configured.equals("#123B5D", true)) "#00663D" else configured
        colorFrom(migrated, Color(0xFF00854A))
    }
    val background = remember(design) {
        val configured = design.optString("background_color")
        val migrated = if (configured.isBlank() || configured.equals("#FFFFFF", true) || configured.equals("#F7F9F7", true) || configured.equals("#F7F7F7", true)) "#ECEFF1" else configured
        colorFrom(migrated, Color(0xFFECEFF1))
    }
    val secondary = remember(design) {
        val configured = design.optString("secondary_color")
        val migrated = if (configured.equals("#0D47A1", true) || configured.equals("#2879A8", true)) "#006B45" else configured
        colorFrom(migrated, Color(0xFF006B45))
    }
    val surface = remember(design) { colorFrom(design.optString("surface_color"), Color.White) }
    val textColor = remember(design) { colorFrom(design.optString("text_color"), Color(0xFF1B2B24)) }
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

    CompositionLocalProvider(LocalLayoutDirection provides if (language == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr) {
    MaterialTheme(colorScheme = lightColorScheme(primary = primary, secondary = secondary, background = background, surface = surface, onSurface = textColor, onBackground = textColor)) {
        if (token == null) {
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
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (tab) {
                        "Home" -> ProfileScreen(content, displayName, username)
                        "Services" -> DataScreen(uiText(content, "services_title", "Services"), menu, content, "services_empty", menuDisplaySetting(menu, "layout", "grid"), menuDisplaySetting(menu, "button_position", "center"), menu, "services")
                        "Family" -> DataScreen(uiText(content, "family_title", "Family"), sectionData(content, "family"), content, "family_empty", "list", "start", menu, "family")
                        "Worker" -> DataScreen(uiText(content, "worker_title", "Worker"), sectionData(content, "worker"), content, "worker_empty", "list", "start", menu, "worker")
                        "Other" -> DataScreen(uiText(content, "other_title", "Other"), sectionData(content, "other"), content, "other_empty", "list", "start", menu, "other")
                        else -> SettingsScreen(language, content) { selected -> language = selected; context.getSharedPreferences("av_settings", android.content.Context.MODE_PRIVATE).edit().putString("language", selected).apply() }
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
                            onClick = { tab = item },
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
                        Text("AV", color = Color.White, fontSize = 43.sp, fontWeight = FontWeight.ExtraBold)
                        Text("AVIATION", color = Color.White, fontSize = 16.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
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

@Composable private fun ProfileScreen(content: Any, loginName: String, username: String) {
    val root = content as? JSONObject ?: JSONObject()
    val profileSettings = root.optJSONObject("profile_settings") ?: JSONObject()
    val profileBackground = colorFrom(profileSettings.optString("background_color"), MaterialTheme.colorScheme.background)
    val profileCardColor = colorFrom(profileSettings.optString("profile_card_color"), MaterialTheme.colorScheme.primary)
    val documentCardColor = profileSettings.optString("document_card_color")
    val documentHeaderColor = profileSettings.optString("document_header_color")
    val digitalIdColor = profileSettings.optString("digital_id_color")
    val profileTextColor = colorFrom(profileSettings.optString("profile_text_color"), Color.White)
    val profileSubtitleColor = colorFrom(profileSettings.optString("profile_subtitle_color"), Color.White.copy(alpha = .8f))
    val documentTextColor = profileSettings.optString("document_text_color")
    val detailsCardColor = colorFrom(profileSettings.optString("details_card_color"), MaterialTheme.colorScheme.surface)
    val detailsCardRadius = profileSettings.optString("details_card_radius").toFloatOrNull()?.coerceIn(0f, 48f) ?: 14f
    val detailsCardPadding = profileSettings.optString("details_card_padding").toFloatOrNull()?.coerceIn(4f, 40f) ?: 14f
    val detailsRowSpacing = profileSettings.optString("details_row_spacing").toFloatOrNull()?.coerceIn(0f, 48f) ?: 10f
    val detailsFieldAlignment = when (profileSettings.optString("details_field_alignment", "start").lowercase()) {
        "center" -> Alignment.CenterHorizontally
        "end" -> Alignment.End
        else -> Alignment.Start
    }
    val showDetailsIcons = profileSettings.optBoolean("show_profile_detail_icons", true)
    val profileCardRadius = profileSettings.optString("profile_card_radius").toFloatOrNull()?.coerceIn(0f, 48f) ?: 22f
    val profileCardPadding = profileSettings.optString("profile_card_padding").toFloatOrNull()?.coerceIn(0f, 48f) ?: 20f
    val profilePhotoSize = profileSettings.optString("profile_photo_size").toFloatOrNull()?.coerceIn(40f, 180f) ?: 108f
    val profileNameSize = profileSettings.optString("profile_name_size").toFloatOrNull()?.coerceIn(12f, 40f) ?: 22f
    val documentCardRadius = profileSettings.optString("document_card_radius").toFloatOrNull()?.coerceIn(0f, 48f) ?: 18f
    val documentCardPadding = profileSettings.optString("document_card_padding").toFloatOrNull()?.coerceIn(4f, 40f) ?: 15f
    val digitalIdRadius = profileSettings.optString("digital_id_radius").toFloatOrNull()?.coerceIn(0f, 48f) ?: 18f
    val digitalIdPadding = profileSettings.optString("digital_id_padding").toFloatOrNull()?.coerceIn(4f, 40f) ?: 16f
    val profileCardWidth = (profileSettings.optString("profile_card_width").toFloatOrNull() ?: 100f).coerceIn(50f, 100f) / 100f
    val profileCardMinHeight = profileSettings.optString("profile_card_min_height").toFloatOrNull()?.coerceIn(0f, 500f) ?: 0f
    val documentCardWidth = (profileSettings.optString("document_card_width").toFloatOrNull() ?: 100f).coerceIn(50f, 100f) / 100f
    val documentImageHeight = profileSettings.optString("document_image_height").toFloatOrNull()?.coerceIn(80f, 360f) ?: 220f
    val digitalIdWidth = (profileSettings.optString("digital_id_width").toFloatOrNull() ?: 100f).coerceIn(50f, 100f) / 100f
    val documentFieldColumns = profileSettings.optString("document_field_columns").toIntOrNull()?.coerceIn(1, 3) ?: 2
    val profileSectionSpacing = profileSettings.optString("profile_section_spacing").toFloatOrNull()?.coerceIn(0f, 48f) ?: 14f
    val profilePhotoNameSpacing = profileSettings.optString("profile_photo_name_spacing").toFloatOrNull()?.coerceIn(0f, 48f) ?: 12f
    val profileNameIdSpacing = profileSettings.optString("profile_name_id_spacing").toFloatOrNull()?.coerceIn(0f, 48f) ?: 14f
    val documentRowSpacing = profileSettings.optString("document_row_spacing").toFloatOrNull()?.coerceIn(0f, 48f) ?: 14f
    val documentColumnSpacing = profileSettings.optString("document_column_spacing").toFloatOrNull()?.coerceIn(0f, 48f) ?: 12f
    val documentLabelValueSpacing = profileSettings.optString("document_label_value_spacing").toFloatOrNull()?.coerceIn(0f, 24f) ?: 3f
    val contentAlignment = when (profileSettings.optString("profile_content_alignment", "center").lowercase()) {
        "start" -> Alignment.Start
        "end" -> Alignment.End
        else -> Alignment.CenterHorizontally
    }
    val photoAlignment = when (profileSettings.optString("profile_photo_alignment", "center").lowercase()) {
        "start" -> Alignment.Start
        "end" -> Alignment.End
        else -> Alignment.CenterHorizontally
    }
    val documentCardAlignment = when (profileSettings.optString("document_card_alignment", "start").lowercase()) {
        "center" -> Alignment.CenterHorizontally
        "end" -> Alignment.End
        else -> Alignment.Start
    }
    val documentFieldAlignment = when (profileSettings.optString("document_field_alignment", "start").lowercase()) {
        "center" -> Alignment.CenterHorizontally
        "end" -> Alignment.End
        else -> Alignment.Start
    }
    val profile = root.optJSONObject("profile") ?: JSONObject()
    val residentId = root.optJSONObject("resident_id") ?: JSONObject()
    val localizedName = if (appLanguage == "ar") profile.optString("name_ar").ifBlank { residentId.optString("name_ar") } else profile.optString("name_en").ifBlank { residentId.optString("name_en") }
    val name = localizedName.ifBlank { profile.optString("name") }.ifBlank { residentId.optString("name") }.ifBlank { loginName }.ifBlank { "—" }
    val idNumber = profile.optString("id_number").ifBlank { residentId.optString("number") }.ifBlank { "—" }
    val photoUrl = profile.optString("profile_image_url")
    val details = profile.optJSONObject("details") ?: JSONObject()
    val company = root.optJSONObject("company") ?: JSONObject()
    val companyName = if (appLanguage == "ar") company.optString("name_ar").ifBlank { company.optString("name_en") } else company.optString("name_en").ifBlank { company.optString("name_ar") }
    val companyRegistration = if (appLanguage == "ar") company.optString("registration_number_ar").ifBlank { company.optString("registration_number") } else company.optString("registration_number").ifBlank { company.optString("registration_number_ar") }
    val digitalNationality = localizedDocumentValue(residentId, "nationality").ifBlank { details.optString("nationality") }
    var showDigitalId by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize().background(profileBackground).padding(16.dp), verticalArrangement = Arrangement.spacedBy(profileSectionSpacing.dp)) {
        item { Text(uiText(content, "profile_title", "Profile"), fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        item {
            Surface(color = profileCardColor, shape = RoundedCornerShape(profileCardRadius.dp), modifier = Modifier.fillMaxWidth().wrapContentWidth(contentAlignment).fillMaxWidth(profileCardWidth).heightIn(min = profileCardMinHeight.dp)) {
                Column(Modifier.fillMaxWidth().padding(profileCardPadding.dp), horizontalAlignment = contentAlignment) {
                    if (profileSettings.optBoolean("show_profile_photo", true)) Surface(color = Color.White.copy(alpha = .18f), shape = RoundedCornerShape(64.dp), modifier = Modifier.align(photoAlignment).size(profilePhotoSize.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            if (photoUrl.isNotBlank()) RemoteProfileImage(photoUrl, "Profile photo", Modifier.size(profilePhotoSize.dp))
                            else Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size((profilePhotoSize * .58f).dp))
                        }
                    }
                    Spacer(Modifier.height(profilePhotoNameSpacing.dp))
                    Text(name, fontSize = profileNameSize.sp, fontWeight = FontWeight.Bold, color = profileTextColor)
                    if (profileSettings.optBoolean("show_profile_username", true)) Text(username, color = profileSubtitleColor, fontSize = 13.sp)
                    Spacer(Modifier.height(profileNameIdSpacing.dp))
                    if (profileSettings.optBoolean("show_profile_id_number", true)) Surface(color = Color.White.copy(alpha = .14f), shape = RoundedCornerShape(12.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Badge, null, tint = Color.White)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(uiText(content, "profile_id_number", "ID Number"), color = Color.White.copy(alpha = .75f), fontSize = 11.sp)
                                Text(idNumber, color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
        if (profileSettings.optBoolean("show_profile_details", true)) item { Text(uiText(content, "profile_details_heading", "Personal Information"), fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        val profileOrder = profileSettings.optString("section_order", "passport,resident_id,details,digital_id").split(",").map { it.trim().lowercase() }
        profileOrder.forEach { section ->
            when (section) {
                "passport" -> if (profileSettings.optBoolean("show_passport", true)) item {
                    DocumentProfileCard(uiText(content, "profile_passport_title", "My Passport"), root.optJSONObject("passport") ?: JSONObject(), content, Icons.Default.MenuBook, cardColorHex = documentCardColor, headerColorHex = documentHeaderColor, textColorHex = documentTextColor, cornerRadius = documentCardRadius, innerPadding = documentCardPadding, cardWidth = documentCardWidth, fieldColumns = documentFieldColumns, imageHeight = documentImageHeight, rowSpacing = documentRowSpacing, columnSpacing = documentColumnSpacing, labelValueSpacing = documentLabelValueSpacing, cardAlignment = documentCardAlignment, fieldAlignment = documentFieldAlignment)
                }
                "resident_id" -> if (profileSettings.optBoolean("show_resident_id", true)) item {
                    DocumentProfileCard(uiText(content, "profile_resident_id_title", "My Resident ID"), root.optJSONObject("resident_id") ?: JSONObject(), content, Icons.Default.Badge, showImage = true, cardColorHex = documentCardColor, headerColorHex = documentHeaderColor, textColorHex = documentTextColor, cornerRadius = documentCardRadius, innerPadding = documentCardPadding, cardWidth = documentCardWidth, fieldColumns = documentFieldColumns, imageHeight = documentImageHeight, rowSpacing = documentRowSpacing, columnSpacing = documentColumnSpacing, labelValueSpacing = documentLabelValueSpacing, cardAlignment = documentCardAlignment, fieldAlignment = documentFieldAlignment)
                }
                "details" -> if (profileSettings.optBoolean("show_profile_details", true)) {
                    item { Text(uiText(content, "profile_details_heading", "Personal Information"), fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(detailsRowSpacing.dp)) {
                            ProfileInfoRow(Icons.Default.PersonOutline, uiText(content, "profile_display_name", "Full Name"), name, detailsCardColor, detailsCardRadius, detailsCardPadding, detailsFieldAlignment, showDetailsIcons)
                            ProfileInfoRow(Icons.Default.Badge, uiText(content, "profile_id_number", "ID Number"), idNumber, detailsCardColor, detailsCardRadius, detailsCardPadding, detailsFieldAlignment, showDetailsIcons)
                            ProfileInfoRow(Icons.Default.AccountCircle, uiText(content, "profile_username", "Username"), username, detailsCardColor, detailsCardRadius, detailsCardPadding, detailsFieldAlignment, showDetailsIcons)
                            if (details.length() > 0) {
                                val keys = details.keys().asSequence().filter { !it.endsWith("_ar") && !it.endsWith("_en") }.toList()
                                keys.forEach { key -> ProfileInfoRow(Icons.Default.Info, human(key), localizedString(details, key), detailsCardColor, detailsCardRadius, detailsCardPadding, detailsFieldAlignment, showDetailsIcons) }
                            }
                        }
                    }
                }
                "digital_id" -> if (profileSettings.optBoolean("show_digital_id", true)) item {
                    Text(uiText(content, "profile_digital_id", "Digital ID"), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Surface(onClick = { showDigitalId = true }, color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(), shadowElevation = 2.dp) {
                        Column(Modifier.padding(16.dp)) {
                            DigitalIdentityPreview(name, idNumber, photoUrl, digitalNationality, companyName, companyRegistration, content, Modifier.fillMaxWidth(digitalIdWidth), digitalIdColor, digitalIdRadius, digitalIdPadding)
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Badge, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(uiText(content, "profile_view_digital_id", "View Digital ID"), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Icon(Icons.Default.OpenInFull, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
    if (showDigitalId) AlertDialog(
        onDismissRequest = { showDigitalId = false },
        title = { Text(uiText(content, "profile_digital_id", "Digital ID")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DigitalIdentityPreview(name, idNumber, photoUrl, digitalNationality, companyName, companyRegistration, content, Modifier.fillMaxWidth(), digitalIdColor, digitalIdRadius, digitalIdPadding)
                Text(uiText(content, "digital_id_preview_notice", "Independent app preview generated from your saved profile data; not an official government credential."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
            }
        },
        confirmButton = { TextButton(onClick = { showDigitalId = false }) { Text(uiText(content, "Close", "Close")) } }
    )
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
    Column(Modifier.fillMaxSize().background(colorFrom(pageBackground, MaterialTheme.colorScheme.background)).padding(18.dp)) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = colorFrom(pageHeaderColor, MaterialTheme.colorScheme.onBackground))
        Spacer(Modifier.height(12.dp))
        if (rows.isEmpty()) {
            InfoCard(uiText(content, "empty_state_title", "Nothing to show yet"), uiText(content, emptyKey, "No published items yet. Add content in Generator."))
        } else if (pageLayout.equals("grid", true) || (pageLayout == "auto" && emptyKey == "services_empty")) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.take(60).chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ServiceGridCard(pair[0].first, pair[0].second, Modifier.weight(1f), menuIconKey(data, pair[0].first), pagePosition, menuItemValue(data, pair[0].first, "button_color").ifBlank { pageButtonColor }, menuItemValue(data, pair[0].first, "text_color").ifBlank { pageTextColor }, menuItemValue(data, pair[0].first, "button_size").ifBlank { pageButtonSize }, menuItemValue(data, pair[0].first, "icon_url")) { selected = pair[0] }
                        if (pair.size > 1) ServiceGridCard(pair[1].first, pair[1].second, Modifier.weight(1f), menuIconKey(data, pair[1].first), pagePosition, menuItemValue(data, pair[1].first, "button_color").ifBlank { pageButtonColor }, menuItemValue(data, pair[1].first, "text_color").ifBlank { pageTextColor }, menuItemValue(data, pair[1].first, "button_size").ifBlank { pageButtonSize }, menuItemValue(data, pair[1].first, "icon_url")) { selected = pair[1] }
                        else Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(rows) { row ->
                    Surface(onClick = { selected = row }, color = colorFrom(pageCardColor, MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(), shadowElevation = 1.dp) {
                        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Description, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(row.first, fontWeight = FontWeight.SemiBold)
                                if (row.second.isNotBlank()) Text(row.second, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 2)
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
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
                val t = localizedString(v, "title").ifBlank { localizedString(v, "name") }.ifBlank { "Item ${i+1}" }
                val d = localizedString(v, "description").ifBlank { localizedString(v, "subtitle") }.ifBlank { localizedString(v, "text") }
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