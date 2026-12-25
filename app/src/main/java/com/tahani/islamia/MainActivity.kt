package com.tahani.islamia

import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TextFields
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tahani.islamia.data.*
import com.tahani.islamia.render.CardRenderer
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.util.UUID

private val DeepGreen = Color(0xFF153E32)
private val Emerald = Color(0xFF287052)
private val Gold = Color(0xFFD7B76C)
private val Cream = Color(0xFFFAF7EF)
private val Ink = Color(0xFF22352C)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = CardDatabase.get(this)
        val preferences = Preferences(this)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = DeepGreen, secondary = Gold, background = Cream, surface = Color.White)) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TahaniApp(database.cards(), preferences)
                }
            }
        }
    }
}

@Composable
private fun TahaniApp(dao: CardDao, preferences: Preferences) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cards by dao.observeCards().collectAsStateWithLifecycle(emptyList())
    val favorites by dao.observeFavorites().collectAsStateWithLifecycle(emptyList())
    val defaultFont by preferences.font.collectAsStateWithLifecycle("تجوّل")
    val exportQuality by preferences.quality.collectAsStateWithLifecycle("قصة 1080 × 1920")
    var screen by remember { mutableStateOf("home") }
    var selected by remember { mutableStateOf(occasions.first()) }
    var editor by remember { mutableStateOf(EditorState(font = defaultFont)) }
    var toast by remember { mutableStateOf("") }
    var showExport by remember { mutableStateOf(false) }
    var lastBackPressedTime by remember { mutableLongStateOf(0L) }
    val neverUpdate by preferences.neverUpdate.collectAsStateWithLifecycle(false)
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }

    val appVersionName = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrDefault("1.0.2") ?: "1.0.2"
    }

    fun openPlayStore() {
        val packageName = context.packageName
        val market = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=$packageName"))
        runCatching { context.startActivity(market) }.onFailure {
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://play.google.com/store/apps/details?id=$packageName")))
        }
    }

    fun checkForUpdates(isManual: Boolean = false) {
        runCatching {
            val appUpdateManager = AppUpdateManagerFactory.create(context)
            appUpdateManager.appUpdateInfo.addOnSuccessListener { appUpdateInfo ->
                if (appUpdateInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE) {
                    showUpdateDialog = true
                } else if (isManual) {
                    toast = "تطبيقك يعمل بأحدث إصدار ($appVersionName)"
                }
            }.addOnFailureListener {
                if (isManual) {
                    toast = "تطبيقك يعمل بأحدث إصدار ($appVersionName)"
                }
            }
        }.onFailure {
            if (isManual) {
                toast = "تطبيقك يعمل بأحدث إصدار ($appVersionName)"
            }
        }
    }

    LaunchedEffect(neverUpdate) {
        if (!neverUpdate) {
            checkForUpdates(isManual = false)
        }
    }

    BackHandler {
        when {
            screen == "editor" -> screen = "home"
            screen == "occasion" -> screen = "categories"
            screen != "home" -> screen = "home"
            else -> {
                val currentTime = System.currentTimeMillis()
                if (currentTime - lastBackPressedTime < 2000) {
                    (context as? ComponentActivity)?.finish()
                } else {
                    lastBackPressedTime = currentTime
                    Toast.makeText(context, "اضغط مرة أخرى للخروج من التطبيق", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val filename = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val col = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (col >= 0 && cursor.moveToFirst()) cursor.getString(col) else null
                } ?: "arabic-font.ttf"
                require(filename.endsWith(".ttf", true) || filename.endsWith(".otf", true))
                val dir = File(context.filesDir, "fonts").apply { mkdirs() }
                val target = File(dir, filename.replace(Regex("[^A-Za-z0-9._-]"), "_"))
                context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use(input::copyTo) }
                    ?: error("تعذر قراءة ملف الخط")
                android.graphics.Typeface.createFromFile(target)
                preferences.setFont("custom:${target.absolutePath}")
                toast = "تم استيراد الخط وتعيينه افتراضياً"
            }.onFailure { toast = "تعذر استيراد الخط؛ اختر ملف TTF أو OTF صالحاً" }
        }
    }

    fun startEditor(occasion: Occasion, message: String = greetingMessages.first { it.occasionId == occasion.id }.text) {
        selected = occasion
        editor = EditorState(occasionId = occasion.id, occasionTitle = occasion.title, message = message,
            background = occasions.indexOf(occasion).coerceAtLeast(0) % 5, font = defaultFont)
        screen = "editor"
    }
    fun openSaved(card: SavedCard) {
        selected = occasions.firstOrNull { it.id == card.occasionId } ?: occasions.last()
        editor = EditorState(card.id, card.occasionId, card.occasionTitle, card.message, card.sender, card.recipient, card.signature,
            card.background.coerceIn(0, 4), card.textColor, card.font, card.fontSize, card.alignment, card.textPosition, card.lineSpacing, card.decorations, card.senderFirst)
        screen = "editor"
    }
    fun persist(favorite: Boolean? = null) {
        scope.launch {
            val id = editor.id.ifBlank { UUID.randomUUID().toString() }
            if (editor.id.isBlank()) editor = editor.copy(id = id)
            val oldFavorite = cards.firstOrNull { it.id == id }?.favorite ?: false
            dao.save(SavedCard(id, editor.occasionId, editor.occasionTitle, editor.message, editor.sender, editor.recipient,
                editor.signature, editor.background, editor.textColor, editor.font, editor.fontSize, editor.alignment,
                editor.textPosition, editor.lineSpacing, editor.decorations, editor.senderFirst, favorite ?: oldFavorite, System.currentTimeMillis()))
        }
    }
    fun renderBitmap(): Bitmap {
        val (w, h) = when (exportQuality) {
            "قصة 1080 × 1920" -> 1080 to 1920
            "منشور 1080 × 1350" -> 1080 to 1350
            else -> 1080 to 1080
        }
        return CardRenderer.render(context, editor, w, h)
    }

    LaunchedEffect(toast) {
        if (toast.isNotBlank()) {
            Toast.makeText(context, toast, Toast.LENGTH_SHORT).show()
            kotlinx.coroutines.delay(1800)
            toast = ""
        }
    }

    if (screen == "editor") {
        val isFavorite = cards.firstOrNull { it.id == editor.id }?.favorite == true
        EditorScreen(
            state = editor,
            isFavorite = isFavorite,
            onState = { editor = it },
            onBack = { screen = "home" },
            onSave = {
                val id = editor.id.ifBlank { UUID.randomUUID().toString() }
                editor = editor.copy(id = id)
                persist(favorite = true)
                toast = "تم حفظ التهنئة في المفضلة ♥"
            },
            onFavorite = {
                val id = editor.id.ifBlank { UUID.randomUUID().toString() }
                editor = editor.copy(id = id)
                persist(!isFavorite)
                toast = if (isFavorite) "أزيل من المفضلة" else "أضيف إلى المفضلة ♥"
            },
            onShare = {
                runCatching { CardRenderer.share(context, renderBitmap(), editor.occasionTitle) }
                    .onFailure { toast = "تعذرت مشاركة الصورة" }
            },
            onExport = { showExport = true }
        )
        if (showExport) {
            AlertDialog(onDismissRequest = { showExport = false }, title = { Text("حفظ الصورة") },
                text = { Text("اختر مقاس البطاقة") },
                confirmButton = {
                    Column {
                val formats = listOf("قصة 1080 × 1920" to (1080 to 1920), "منشور 1080 × 1350" to (1080 to 1350), "مربع 1080" to (1080 to 1080)).sortedByDescending { it.first == exportQuality }
                formats.forEach { (label, size) ->
                            TextButton(onClick = {
                                showExport = false
                                scope.launch {
                                    preferences.setQuality(label)
                                    val result = CardRenderer.saveToGallery(context, CardRenderer.render(context, editor, size.first, size.second), "تهاني-${editor.occasionId}")
                                    toast = if (result != null) "حُفظت الصورة في معرض الصور" else "تعذر حفظ الصورة"
                                }
                            }) { Text(label, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
                        }
                    }
                }, dismissButton = { TextButton(onClick = { showExport = false }) { Text("إلغاء") } })
        }
        return
    }

    Scaffold(
        containerColor = Cream,
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                val entries = listOf(Triple("home", "الرئيسية", Icons.Default.Home), Triple("categories", "المناسبات", Icons.Default.AutoAwesome), Triple("favorites", "المفضلة", Icons.Default.Favorite), Triple("settings", "الإعدادات", Icons.Default.Settings))
                entries.forEach { (id, label, icon) ->
                    NavigationBarItem(selected = screen == id || (id == "categories" && screen == "occasion"), onClick = { screen = id }, icon = { Icon(icon, null) }, label = { Text(label, fontSize = 11.sp) })
                }
            }
        },
        floatingActionButton = {
            if (screen != "settings") FloatingActionButton(onClick = { showSearchSheet = true }, containerColor = DeepGreen, contentColor = Color.White) { Icon(Icons.Default.Add, "إنشاء بطاقة") }
        }
    ) { padding ->
        when (screen) {
            "home" -> HomeScreen(cards, favorites, onOccasion = { selected = it; screen = "occasion" }, onCreate = { startEditor(it) }, onOpen = ::openSaved, onFavorite = { card -> scope.launch { dao.setFavorite(card.id, !card.favorite) } }, modifier = Modifier.padding(padding))
            "categories" -> CategoryScreen(onOpen = { selected = it; screen = "occasion" }, modifier = Modifier.padding(padding))
            "occasion" -> OccasionScreen(selected, onBack = { screen = "categories" }, onMessage = { startEditor(selected, it) }, modifier = Modifier.padding(padding))
            "favorites" -> SavedScreen("المفضلة", favorites, ::openSaved, { card -> scope.launch { dao.setFavorite(card.id, false) } }, { card -> scope.launch { dao.delete(card.id) } }, modifier = Modifier.padding(padding))
            "settings" -> SettingsScreen(defaultFont, exportQuality, onFont = { scope.launch { preferences.setFont(it) } }, onImportFont = { fontPicker.launch(arrayOf("font/ttf", "font/otf", "application/octet-stream", "*/*")) }, onQuality = { scope.launch { preferences.setQuality(it) } }, onShare = {
                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, "اكتشف تطبيق تهاني إسلامية لصناعة بطاقات المناسبات ومشاركتها:\nhttps://atqan.great-site.net/tahani/")
                context.startActivity(android.content.Intent.createChooser(intent, "مشاركة التطبيق"))
            }, onRate = {
                val market = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=${context.packageName}"))
                runCatching { context.startActivity(market) }.onFailure {
                    context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}")))
                }
            }, onCheckUpdate = { checkForUpdates(isManual = true) }, modifier = Modifier.padding(padding))
            else -> HomeScreen(cards, favorites, onOccasion = { selected = it; screen = "occasion" }, onCreate = { startEditor(it) }, onOpen = ::openSaved, onFavorite = { card -> scope.launch { dao.setFavorite(card.id, !card.favorite) } }, modifier = Modifier.padding(padding))
        }
    }

    if (showUpdateDialog) {
        AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            icon = { Icon(Icons.Default.SystemUpdate, null, tint = Emerald) },
            title = { Text("تحديث جديد متوفر", fontWeight = FontWeight.Bold) },
            text = { Text("يتوفر إصدار جديد من تطبيق تهاني إسلامية يحتوي على تحسينات ومميزات جديدة. هل تريد التحديث الآن؟") },
            confirmButton = {
                TextButton(onClick = {
                    showUpdateDialog = false
                    openPlayStore()
                }) {
                    Text("نعم", color = Emerald, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showUpdateDialog = false
                        scope.launch { preferences.setNeverUpdate(true) }
                        toast = "لن يتم تذكيرك بالتحديث تلقائياً"
                    }) {
                        Text("لا تعرض أبداً", color = Color.Gray)
                    }
                    TextButton(onClick = { showUpdateDialog = false }) {
                        Text("لا", color = Ink)
                    }
                }
            }
        )
    }

    if (showSearchSheet) {
        OccasionSearchSheet(
            onDismiss = { showSearchSheet = false },
            onSelectOccasion = { occasion ->
                startEditor(occasion)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OccasionSearchSheet(
    onDismiss: () -> Unit,
    onSelectOccasion: (Occasion) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val generalOccasion = remember { occasions.first { it.id == "general" } }

    val filteredOccasions = remember(searchQuery) {
        val query = searchQuery.trim()
        if (query.isBlank()) {
            occasions
        } else {
            occasions.filter {
                it.title.contains(query, ignoreCase = true) ||
                it.subtitle.contains(query, ignoreCase = true) ||
                it.id.contains(query, ignoreCase = true)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Cream,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "ابحث عن المناسبة",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepGreen
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, "إغلاق")
                }
            }

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("اكتب اسم المناسبة (رمضان، عيد، جمعة...)") },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = Emerald) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, "مسح", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Emerald,
                    unfocusedBorderColor = Color(0xFFC7D3C8)
                )
            )

            Spacer(Modifier.height(16.dp))

            if (filteredOccasions.isEmpty()) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                        .clickable {
                            onDismiss()
                            onSelectOccasion(generalOccasion)
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("🌸", fontSize = 38.sp)
                        Text(
                            "لم نجد مناسبة باسم \"$searchQuery\"",
                            fontWeight = FontWeight.Bold,
                            color = Ink,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "اضغط هنا للبدء بـ \"تهاني إسلامية عامة\"",
                            color = Emerald,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    items(filteredOccasions) { occasion ->
                        OccasionTile(
                            occasion = occasion,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            onDismiss()
                            onSelectOccasion(occasion)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(cards: List<SavedCard>, favorites: List<SavedCard>, onOccasion: (Occasion) -> Unit, onCreate: (Occasion) -> Unit, onOpen: (SavedCard) -> Unit, onFavorite: (SavedCard) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column { Text("السلام عليكم", color = Emerald, fontSize = 13.sp); Text("تهاني إسلامية", color = DeepGreen, fontSize = 25.sp, fontWeight = FontWeight.Bold) }
                Box(Modifier.size(48.dp).clip(CircleShape).background(Color(0xFFE7EEDC)), contentAlignment = Alignment.Center) { Text("☪", color = Emerald, fontSize = 27.sp) }
            }
        }
        item {
            val today = occasionForToday()
            Card(shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = DeepGreen), modifier = Modifier.fillMaxWidth().height(200.dp)) {
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(DeepGreen, Color(0xFF39765B)))).clickable { onCreate(today) }.padding(22.dp)) {
                    Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(.74f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("✦  تهنئة اليوم", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(today.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("اصنع بطاقة وشاركها مع من تحب", color = Color(0xFFDDE9DF), fontSize = 13.sp)
                        Text("ابدأ الآن  ←", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(today.emoji, Modifier.align(Alignment.TopEnd), fontSize = 38.sp)
                    Text("۞", Modifier.align(Alignment.BottomEnd), fontSize = 82.sp, color = Color(0x337FBD91))
                }
            }
        }
        item { SectionTitle("ابدأ بمناسبة", "كل مناسبة لها طابعها") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                occasions.take(6).forEach { occasion ->
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.width(116.dp).height(112.dp).clickable { onOccasion(occasion) }) {
                        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Text(occasion.emoji, fontSize = 25.sp)
                            Text(occasion.title.removePrefix("تهاني "), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        }
                    }
                }
            }
        }
        item { SectionTitle("جميع المناسبات", "تصفح مكتبة التهاني") }
        items(occasions.chunked(2)) { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                pair.forEach { occ -> OccasionTile(occ, Modifier.weight(1f)) { onOccasion(occ) } }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (cards.isNotEmpty()) {
            item { SectionTitle("استخدمتها مؤخراً", "تابع تعديل تصاميمك") }
            items(cards.take(4)) { SavedCardRow(it, onClick = { onOpen(it) }, onFavorite = { onFavorite(it) }) }
        }
        if (favorites.isNotEmpty()) item { Text("لديك ${favorites.size} بطاقة في المفضلة ♥", color = Emerald, modifier = Modifier.padding(vertical = 8.dp)) }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) { Text(title, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold); Text(subtitle, color = Color(0xFF77857C), fontSize = 12.sp) }
}

@Composable
private fun OccasionTile(occasion: Occasion, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(modifier.height(98.dp).clickable(onClick = onClick), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.fillMaxSize().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Color(occasion.accent.toInt()).copy(alpha = .12f)), contentAlignment = Alignment.Center) { Text(occasion.emoji, fontSize = 22.sp) }
            Text(occasion.title, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp, maxLines = 2)
        }
    }
}

@Composable
private fun CategoryScreen(onOpen: (Occasion) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text("المناسبات الإسلامية", color = DeepGreen, fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.padding(top = 24.dp, bottom = 5.dp))
        Text("اختر المناسبة لاكتشاف رسائلها وقوالبها", color = Color.Gray, fontSize = 13.sp, modifier = Modifier.padding(bottom = 15.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(11.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
            items(occasions) { occ -> OccasionTile(occ, Modifier.fillMaxWidth().height(84.dp)) { onOpen(occ) } }
        }
    }
}

@Composable
private fun OccasionScreen(occasion: Occasion, onBack: () -> Unit, onMessage: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "رجوع") }
            Column { Text(occasion.title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = DeepGreen); Text("20 تهنئة جاهزة للاختيار", fontSize = 12.sp, color = Color.Gray) }
        }
        LazyColumn(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(greetingMessages.filter { it.occasionId == occasion.id }) { msg ->
                Card(shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth().clickable { onMessage(msg.text) }) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("رسالة ${msg.id.substringAfterLast('-').toInt() + 1}", color = Emerald, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(msg.length, color = Color(0xFF8A8F89), fontSize = 11.sp)
                        }
                        Text(msg.text, color = Ink, fontSize = 14.sp, lineHeight = 22.sp)
                        Text("استخدم هذه التهنئة  ←", color = Emerald, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Start))
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedScreen(title: String, cards: List<SavedCard>, onOpen: (SavedCard) -> Unit, onFavorite: (SavedCard) -> Unit, onDelete: (SavedCard) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text(title, color = DeepGreen, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 24.dp, bottom = 14.dp))
        if (cards.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("♡", color = Gold, fontSize = 54.sp); Text("لا توجد بطاقات محفوظة بعد", color = Color.Gray) } }
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 18.dp)) { items(cards, key = { it.id }) { SavedCardRow(it, { onOpen(it) }, { onFavorite(it) }, { onDelete(it) }) } }
    }
}

@Composable
private fun SavedCardRow(card: SavedCard, onClick: () -> Unit, onFavorite: () -> Unit, onDelete: (() -> Unit)? = null) {
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(54.dp, 65.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(Color(0xFF1C4A39), Color(0xFF71916A)))), contentAlignment = Alignment.Center) { Text("☪", color = Gold, fontSize = 24.sp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { Text(card.occasionTitle, color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp); Text(card.message, color = Color.Gray, fontSize = 11.sp, maxLines = 2, lineHeight = 16.sp) }
            IconButton(onClick = onFavorite) { Icon(if (card.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "المفضلة", tint = if (card.favorite) Color(0xFFD46062) else Emerald) }
            if (onDelete != null) IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "حذف", tint = Color(0xFF9B7770)) }
        }
    }
}

@Composable
private fun EditorScreen(
    state: EditorState,
    isFavorite: Boolean,
    onState: (EditorState) -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onFavorite: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit
) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().systemBarsPadding().background(Cream)) {
        Row(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "رجوع") }
            Text("تحرير التهنئة", Modifier.weight(1f), color = DeepGreen, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = onFavorite) { Icon(if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "المفضلة", tint = if (isFavorite) Color(0xFFD46062) else Emerald) }
            IconButton(onClick = onSave) { Icon(Icons.Default.Save, "حفظ", tint = Emerald) }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val isExpanded = this.maxWidth >= 600.dp
            if (isExpanded) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val bitmap = remember(state) { CardRenderer.render(context, state, 540, 720) }
                    Box(
                        Modifier
                            .weight(0.44f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap.asImageBitmap(),
                            "معاينة البطاقة",
                            Modifier
                                .fillMaxHeight()
                                .aspectRatio(0.75f)
                                .clip(RoundedCornerShape(22.dp))
                        )
                    }
                    Column(
                        Modifier
                            .weight(0.56f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(15.dp)
                    ) {
                        EditorTextSection(state, onState)
                        EditorBackgroundSection(context, state, onState)
                        EditorFontSection(state, onState)
                        EditorActionButtons(onSave, onExport, onShare)
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    LazyColumn(
                        Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(15.dp)
                    ) {
                        item {
                            val bitmap = remember(state) { CardRenderer.render(context, state, 540, 720) }
                            Image(
                                bitmap.asImageBitmap(),
                                "معاينة البطاقة",
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 430.dp)
                                    .aspectRatio(.75f)
                                    .clip(RoundedCornerShape(22.dp))
                            )
                        }
                        item { EditorTextSection(state, onState) }
                        item { EditorBackgroundSection(context, state, onState) }
                        item { EditorFontSection(state, onState) }
                    }
                    EditorActionButtons(onSave, onExport, onShare)
                }
            }
        }
    }
}

@Composable
private fun EditorTextSection(state: EditorState, onState: (EditorState) -> Unit) {
    var showMessagePicker by remember { mutableStateOf(false) }

    EditorSection(
        title = "نص التهنئة",
        icon = Icons.Default.Edit,
        action = {
            TextButton(
                onClick = { showMessagePicker = true },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(16.dp), tint = Emerald)
                Spacer(Modifier.width(4.dp))
                Text("تغيير التهنئة", color = Emerald, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    ) {
        OutlinedTextField(state.message, { onState(state.copy(message = it)) }, Modifier.fillMaxWidth().heightIn(min = 108.dp), label = { Text("اكتب تهنئتك") }, minLines = 3, shape = RoundedCornerShape(14.dp), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(state.sender, { onState(state.copy(sender = it)) }, Modifier.weight(1f), label = { Text("اسم المرسل") }, singleLine = true, shape = RoundedCornerShape(13.dp))
            OutlinedTextField(state.recipient, { onState(state.copy(recipient = it)) }, Modifier.weight(1f), label = { Text("اسم المستلم") }, singleLine = true, shape = RoundedCornerShape(13.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("موضع اسم المرسل", color = Ink, fontSize = 12.sp)
            ChoiceChip("البداية", state.senderFirst) { onState(state.copy(senderFirst = true)) }
            ChoiceChip("النهاية", !state.senderFirst) { onState(state.copy(senderFirst = false)) }
        }
    }

    if (showMessagePicker) {
        GreetingMessagePickerSheet(
            occasionId = state.occasionId,
            occasionTitle = state.occasionTitle,
            onDismiss = { showMessagePicker = false },
            onSelectMessage = { selectedMessage ->
                onState(state.copy(message = selectedMessage))
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GreetingMessagePickerSheet(
    occasionId: String,
    occasionTitle: String,
    onDismiss: () -> Unit,
    onSelectMessage: (String) -> Unit
) {
    val messages = remember(occasionId) {
        greetingMessages.filter { it.occasionId == occasionId }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Cream,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        "اختر نص تهنئة آخر",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = DeepGreen
                    )
                    Text(
                        "نصوص $occasionTitle (يتم الحفاظ على الصورة والتصميم)",
                        fontSize = 12.sp,
                        color = Color.Gray
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, "إغلاق")
                }
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(messages) { msg ->
                    Card(
                        shape = RoundedCornerShape(17.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectMessage(msg.text)
                                onDismiss()
                            }
                    ) {
                        Column(
                            Modifier.padding(15.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "رسالة ${msg.id.substringAfterLast('-').toInt() + 1}",
                                    color = Emerald,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    msg.length,
                                    color = Color(0xFF8A8F89),
                                    fontSize = 11.sp
                                )
                            }
                            Text(
                                msg.text,
                                color = Ink,
                                fontSize = 14.sp,
                                lineHeight = 22.sp
                            )
                            Text(
                                "استخدم هذا النص  ←",
                                color = Emerald,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.Start)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorBackgroundSection(context: android.content.Context, state: EditorState, onState: (EditorState) -> Unit) {
    EditorSection("الخلفية", Icons.Default.Palette) {
        val thumbnails = remember(state.occasionId) {
            (0..4).map { CardRenderer.renderBackground(context, state.occasionId, it, 150, 200) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            thumbnails.forEachIndexed { index, bitmap ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Card(
                        modifier = Modifier.size(74.dp, 98.dp).clickable { onState(state.copy(background = index)) },
                        shape = RoundedCornerShape(13.dp),
                        border = if (state.background == index) BorderStroke(2.dp, Emerald) else null
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize())
                            if (state.background == index) Icon(Icons.Default.Check, null, Modifier.align(Alignment.TopEnd).padding(5.dp).size(17.dp), tint = Color.White)
                        }
                    }
                    Text(backgroundLabels(state.occasionId)[index], color = if (state.background == index) Emerald else Color.Gray, fontSize = 10.sp, fontWeight = if (state.background == index) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        Text("خمس خلفيات مصممة خصيصاً للمناسبة، جاهزة دون إنترنت", color = Color.Gray, fontSize = 11.sp)
    }
}

@Composable
private fun EditorFontSection(state: EditorState, onState: (EditorState) -> Unit) {
    EditorSection("الخط والتنسيق", Icons.Default.TextFields) {
        Text("نوع الخط", color = Ink, fontSize = 13.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            (listOf("تجوّل", "كلايرو", "أميري", "نسخ", "عريض").map { it to it } + if (state.font.startsWith("custom:")) listOf("خط مضاف" to state.font) else emptyList()).forEach { (label, font) -> ChoiceChip(label, state.font == font) { onState(state.copy(font = font)) } }
        }
        Text("حجم الخط  ${state.fontSize.toInt()}", color = Ink, fontSize = 13.sp)
        Slider(state.fontSize, { onState(state.copy(fontSize = it)) }, valueRange = 18f..42f, steps = 11, colors = SliderDefaults.colors(thumbColor = Emerald, activeTrackColor = Emerald))
        Text("لون النص", color = Ink, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(0xFFFFF7E8.toInt(), 0xFFF4D77C.toInt(), 0xFFDAF0D9.toInt(), 0xFFFFFFFF.toInt(), 0xFF20372A.toInt()).forEach { color ->
                Box(Modifier.size(34.dp).clip(CircleShape).background(Color(color)).clickable { onState(state.copy(textColor = color)) }, contentAlignment = Alignment.Center) { if (state.textColor == color) Icon(Icons.Default.Check, null, tint = Emerald, modifier = Modifier.size(17.dp)) }
            }
        }
        Text("محاذاة النص", color = Ink, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("يمين", "وسط", "يسار").forEach { ChoiceChip(it, state.alignment == it) { onState(state.copy(alignment = it)) } } }
        Text("موضع النص", color = Ink, fontSize = 13.sp)
        Slider(state.textPosition, { onState(state.copy(textPosition = it)) }, valueRange = .32f.. .76f, colors = SliderDefaults.colors(thumbColor = Emerald, activeTrackColor = Emerald))
        Text("تباعد الأسطر", color = Ink, fontSize = 13.sp)
        Slider(state.lineSpacing, { onState(state.copy(lineSpacing = it)) }, valueRange = .8f..2.2f, colors = SliderDefaults.colors(thumbColor = Emerald, activeTrackColor = Emerald))
        TextButton(onClick = { onState(EditorState(occasionId = state.occasionId, occasionTitle = state.occasionTitle, font = state.font)) }, modifier = Modifier.align(Alignment.Start)) { Text("إعادة ضبط التصميم") }
    }
}

@Composable
private fun EditorActionButtons(onSave: () -> Unit, onExport: () -> Unit, onShare: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Color.White)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedButton(
            onClick = onSave,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.Save, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(3.dp))
            Text("حفظ", fontSize = 12.sp, maxLines = 1, softWrap = false)
        }
        Button(
            onClick = onExport,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = DeepGreen)
        ) {
            Icon(Icons.Default.Image, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(3.dp))
            Text("تصدير", fontSize = 12.sp, maxLines = 1, softWrap = false)
        }
        Button(
            onClick = onShare,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Emerald)
        ) {
            Icon(Icons.Default.Share, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(3.dp))
            Text("مشاركة", fontSize = 12.sp, maxLines = 1, softWrap = false)
        }
    }
}

private fun backgroundLabels(occasionId: String): List<String> = when (occasionId) {
    "adha" -> listOf("الخراف", "المزرعة", "العيد", "الأضحى", "الأحباب")
    "friday" -> listOf("المسجد", "النقوش", "الشروق", "المآذن", "المحراب")
    "fitr" -> listOf("الفوانيس", "الهلال", "الزينة", "المسجد", "النقوش")
    "ramadan", "last-ten", "qadr" -> listOf("الهلال", "الفوانيس", "النجوم", "الليالي", "المسجد")
    "arafah" -> listOf("الكعبة", "عرفات", "الدعاء", "المسجد", "النقوش")
    "rajab", "shaban" -> listOf("الهلال", "النقوش", "المسجد", "الحدائق", "البركة")
    "hijri" -> listOf("الهجرة", "المحراب", "الشروق", "الهلال", "النقوش")
    "mawlid" -> listOf("المسجد", "الذكرى", "المحراب", "السلام", "الهلال")
    else -> listOf("المسجد", "النقوش", "الطبيعة", "المآذن", "الزخرفة")
}

@Composable
private fun EditorSection(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, action: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(icon, null, tint = Emerald, modifier = Modifier.size(19.dp))
                    Text(title, color = DeepGreen, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                if (action != null) action()
            }
            content()
        }
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = if (selected) DeepGreen else Color(0xFFF2F3ED), border = if (selected) null else BorderStroke(1.dp, Color(0xFFE0E5DD))) {
        Text(label, Modifier.padding(horizontal = 14.dp, vertical = 8.dp), color = if (selected) Color.White else Ink, fontSize = 12.sp)
    }
}

@Composable
private fun SettingsScreen(font: String, quality: String, onFont: (String) -> Unit, onImportFont: () -> Unit, onQuality: (String) -> Unit, onShare: () -> Unit, onRate: () -> Unit, onCheckUpdate: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var showPrivacy by remember { mutableStateOf(false) }
    val currentVersion = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrDefault("1.0.2") ?: "1.0.2"
    }
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 28.dp)
    ) {
        Text("الإعدادات", color = DeepGreen, fontSize = 25.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 24.dp, bottom = 18.dp))
        Text("تفضيلات التطبيق", color = Emerald, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("الخط الافتراضي", color = Ink, fontWeight = FontWeight.SemiBold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf("تجوّل", "كلايرو", "أميري", "نسخ", "عريض").forEach { ChoiceChip(it, font == it) { onFont(it) } }
                    if (font.startsWith("custom:")) ChoiceChip("خط مضاف", true) { onFont(font) }
                }
                TextButton(onClick = onImportFont, modifier = Modifier.align(Alignment.Start)) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(5.dp)); Text("استيراد خط عربي TTF / OTF") }
                HorizontalDivider()
                Text("مقاس التصدير الافتراضي", color = Ink, fontWeight = FontWeight.SemiBold)
                listOf("مربع 1080", "منشور 1080 × 1350", "قصة 1080 × 1920").forEach { Row(Modifier.fillMaxWidth().clickable { onQuality(it) }, verticalAlignment = Alignment.CenterVertically) { RadioButton(quality == it, { onQuality(it) }); Text(it, fontSize = 13.sp) } }
            }
        }
        Spacer(Modifier.height(15.dp))
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column {
                SettingsRow("البحث عن تحديثات", "التحقق من توفر إصدار أحدث على المتجر", Icons.Default.SystemUpdate, onCheckUpdate)
                HorizontalDivider(Modifier.padding(horizontal = 15.dp))
                SettingsRow("مشاركة التطبيق", "أرسل التطبيق إلى أصدقائك", Icons.Default.Share, onShare)
                HorizontalDivider(Modifier.padding(horizontal = 15.dp))
                SettingsRow("سياسة الخصوصية", "بياناتك وبطاقاتك محفوظة على جهازك", Icons.Default.Bookmark, { showPrivacy = true })
                HorizontalDivider(Modifier.padding(horizontal = 15.dp))
                SettingsRow("قيّم التطبيق", "شاركنا رأيك في المتجر", Icons.Default.FavoriteBorder, onRate)
                HorizontalDivider(Modifier.padding(horizontal = 15.dp))
                SettingsRow("عن التطبيق", "تهاني إسلامية · الإصدار $currentVersion", Icons.Default.AutoAwesome, {})
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("صُمم بمحبة لتكون كلمات الخير أقرب", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = Color(0xFF849187), fontSize = 12.sp)
    }
    if (showPrivacy) AlertDialog(onDismissRequest = { showPrivacy = false }, title = { Text("سياسة الخصوصية") }, text = { Text("لا يجمع التطبيق بيانات شخصية ولا يحتاج إلى اتصال بالإنترنت. الرسائل والتصاميم والمفضلة محفوظة محلياً على جهازك. عند مشاركة بطاقة، يفتح التطبيق قائمة المشاركة التي تختار منها التطبيق المستلم." ) }, confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text("حسناً") } })
}

@Composable
private fun SettingsRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(15.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, tint = Emerald)
        Column { Text(title, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp); Text(subtitle, color = Color.Gray, fontSize = 11.sp) }
    }
}

private fun occasionForToday(): Occasion {
    val today = LocalDate.now()
    val hijri = HijrahDate.from(today)
    val month = hijri.get(ChronoField.MONTH_OF_YEAR)
    val day = hijri.get(ChronoField.DAY_OF_MONTH)
    val id = when {
        month == 9 && day == 27 -> "qadr"
        month == 9 && day >= 21 -> "last-ten"
        month == 9 -> "ramadan"
        month == 10 && day == 1 -> "fitr"
        month == 12 && day == 9 -> "arafah"
        month == 12 && day == 10 -> "adha"
        month == 1 && day == 1 -> "hijri"
        month == 8 -> "shaban"
        month == 7 -> "rajab"
        month == 3 && day == 12 -> "mawlid"
        today.dayOfWeek.value == 5 -> "friday"
        else -> "general"
    }
    return occasions.first { it.id == id }
}
