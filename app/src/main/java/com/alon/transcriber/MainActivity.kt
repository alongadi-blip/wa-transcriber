package com.alon.transcriber

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Multi-file picker that opens straight in WhatsApp's voice-notes folder. */
class PickVoiceNotes : ActivityResultContracts.OpenMultipleDocuments() {
    override fun createIntent(context: Context, input: Array<String>): Intent =
        super.createIntent(context, input).putExtra(
            DocumentsContract.EXTRA_INITIAL_URI,
            DocumentsContract.buildDocumentUri(
                "com.android.externalstorage.documents",
                "primary:Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Voice Notes"
            )
        )
}

// .opus files are reported under different MIME types depending on the device
private val AUDIO_TYPES = arrayOf("audio/*", "application/ogg", "application/octet-stream")

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private val picker = registerForActivityResult(PickVoiceNotes()) { uris -> vm.submit(uris) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        setContent { AppTheme { AppScreen(vm, onPick = { picker.launch(AUDIO_TYPES) }) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        val uris = mutableListOf<Uri>()
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val u: Uri? = if (Build.VERSION.SDK_INT >= 33)
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
                u?.let { uris += it }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list: List<Uri>? = if (Build.VERSION.SDK_INT >= 33)
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                list?.let { uris += it }
            }
            else -> return
        }
        if (uris.isEmpty()) {
            intent.clipData?.let { cd ->
                for (i in 0 until cd.itemCount) cd.getItemAt(i).uri?.let { uris += it }
            }
        }
        vm.submit(uris)
    }
}

/* ---------- screens ---------- */

private enum class Screen { Settings, Idle, Results }

@Composable
fun AppScreen(vm: MainViewModel, onPick: () -> Unit) {
    var apiKey by remember { mutableStateOf(vm.prefs.activeKey) }
    var showSettings by remember { mutableStateOf(apiKey.isBlank()) }
    val screen = when {
        showSettings -> Screen.Settings
        vm.items.isEmpty() -> Screen.Idle
        else -> Screen.Results
    }

    Box(Modifier.fillMaxSize()) {
        AuroraBackground()
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopBar(
                    showListActions = vm.items.isNotEmpty() && !showSettings,
                    showSettingsToggle = apiKey.isNotBlank(),
                    settingsOpen = showSettings,
                    onPick = onPick,
                    onClear = { vm.clear() },
                    onToggleSettings = { showSettings = !showSettings }
                )
            }
        ) { pad ->
            Column(Modifier.padding(pad).fillMaxSize()) {
                AnimatedVisibility(
                    visible = vm.update != null && !showSettings,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) { UpdateBanner(vm) }
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        (fadeIn(tween(380)) + slideInVertically(tween(420, easing = FastOutSlowInEasing)) { it / 14 })
                            .togetherWith(fadeOut(tween(180)))
                    },
                    label = "screen",
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) { s ->
                    when (s) {
                        Screen.Settings -> SettingsScreen(vm.prefs) { saved ->
                            apiKey = saved
                            showSettings = false
                            // Retry anything that failed, e.g. because the key was missing or wrong
                            vm.items.filter { it.state is ItemState.Failed }.forEach { vm.retry(it.id) }
                        }
                        Screen.Idle -> IdleScreen(onPick)
                        Screen.Results -> ResultsList(vm)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTextApi::class)
@Composable
private fun TopBar(
    showListActions: Boolean,
    showSettingsToggle: Boolean,
    settingsOpen: Boolean,
    onPick: () -> Unit,
    onClear: () -> Unit,
    onToggleSettings: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GradientBadge(Icons.Rounded.GraphicEq, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "מתמלל",
                style = MaterialTheme.typography.headlineSmall.copy(
                    brush = androidx.compose.ui.graphics.Brush.linearGradient(BrandColors),
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                "הודעות קוליות לטקסט",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AnimatedVisibility(visible = showListActions, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
            Row {
                BarIcon(Icons.Outlined.LibraryMusic, "הוספה מתיקיית ההודעות הקוליות", onPick)
                BarIcon(Icons.Outlined.DeleteSweep, "ניקוי", onClear)
            }
        }
        if (showSettingsToggle) {
            AnimatedContent(
                settingsOpen,
                transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.6f)).togetherWith(fadeOut() + scaleOut()) },
                label = "settingsIcon"
            ) { open ->
                BarIcon(if (open) Icons.Outlined.Close else Icons.Outlined.Settings, "הגדרות", onToggleSettings)
            }
        }
    }
}

@Composable
private fun BarIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        modifier = Modifier.padding(horizontal = 3.dp)
    ) { Icon(icon, contentDescription = description) }
}

@Composable
fun UpdateBanner(vm: MainViewModel) {
    val context = LocalContext.current
    var needsPermission by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(22.dp)

    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(shape).background(BrandGradient)
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(10.dp))
                Text(
                    "גרסה חדשה זמינה",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    color = Color.White, modifier = Modifier.weight(1f)
                )
                if (vm.updating) {
                    CircularProgressIndicator(Modifier.size(24.dp), color = Color.White, strokeWidth = 3.dp)
                } else {
                    Button(
                        onClick = {
                            needsPermission = !vm.installUpdate()
                            if (needsPermission) Updater.openInstallPermissionSettings(context)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0F766E))
                    ) { Text("עדכון", fontWeight = FontWeight.SemiBold) }
                }
            }
            val note = vm.updateError
                ?: if (needsPermission) "בפעם הראשונה בלבד: הפעל \"אפשר ממקור זה\", חזור ולחץ שוב עדכון" else null
            if (note != null) {
                Spacer(Modifier.height(8.dp))
                Text(note, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(prefs: Prefs, onSaved: (String) -> Unit) {
    var engine by remember { mutableStateOf(prefs.engine) }
    var geminiKey by remember { mutableStateOf(prefs.geminiKey) }
    var groqKey by remember { mutableStateOf(prefs.groqKey) }
    var lang by remember { mutableStateOf(prefs.language) }
    var visible by remember { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    val isGemini = engine == Prefs.ENGINE_GEMINI
    val key = if (isGemini) geminiKey else groqKey

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Appear {
            GlassCard {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    SectionTitle(Icons.Outlined.Tune, "מנוע תמלול")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OptionCard(
                            selected = isGemini, title = "Gemini", badge = "מומלץ",
                            subtitle = "של גוגל, חינמי, מעולה בעברית",
                            icon = Icons.Outlined.AutoAwesome,
                            onClick = { engine = Prefs.ENGINE_GEMINI },
                            modifier = Modifier.weight(1f)
                        )
                        OptionCard(
                            selected = !isGemini, title = "Groq", badge = null,
                            subtitle = "Whisper, מהיר מאוד",
                            icon = Icons.Outlined.Bolt,
                            onClick = { engine = Prefs.ENGINE_GROQ },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = key,
                        onValueChange = { if (isGemini) geminiKey = it.trim() else groqKey = it.trim() },
                        label = { Text(if (isGemini) "מפתח Gemini API" else "מפתח Groq API") },
                        placeholder = { Text(if (isGemini) "AIza..." else "gsk_...") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { visible = !visible }) {
                                Icon(
                                    if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (visible) "הסתר מפתח" else "הצג מפתח"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(onClick = {
                        uri.openUri(if (isGemini) "https://aistudio.google.com/apikey" else "https://console.groq.com/keys")
                    }) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isGemini) "קבלת מפתח חינמי ב-Google AI Studio" else "קבלת מפתח חינמי באתר Groq")
                    }
                }
            }
        }

        Appear(delayMs = 90) {
            GlassCard {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    SectionTitle(Icons.Outlined.Translate, "שפת ההודעות")
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = lang == "he", onClick = { lang = "he" },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) { Text("עברית") }
                        SegmentedButton(
                            selected = lang == "", onClick = { lang = "" },
                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                        ) { Text("זיהוי אוטומטי") }
                    }
                }
            }
        }

        Appear(delayMs = 180) {
            GradientButton(
                onClick = {
                    prefs.geminiKey = geminiKey; prefs.groqKey = groqKey
                    prefs.engine = engine; prefs.language = lang
                    onSaved(key)
                },
                enabled = key.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(58.dp)
            ) {
                Icon(Icons.Outlined.Done, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("שמירה", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SectionTitle(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun OptionCard(
    selected: Boolean, title: String, badge: String?, subtitle: String, icon: ImageVector,
    onClick: () -> Unit, modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val border by animateColorAsState(
        if (selected) primary else MaterialTheme.colorScheme.outlineVariant, label = "border"
    )
    val bg by animateColorAsState(
        if (selected) primary.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
        label = "bg"
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = bg,
        border = BorderStroke(if (selected) 2.dp else 1.dp, border),
        modifier = modifier
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selected) GradientBadge(icon, size = 32.dp)
                else Box(
                    Modifier.size(32.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.weight(1f))
                AnimatedVisibility(selected, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "נבחר", tint = primary)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (badge != null) {
                    Spacer(Modifier.width(6.dp))
                    MetaChip(badge)
                }
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun IdleScreen(onPick: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Appear { HeroOrb(Icons.Rounded.Mic) }
        Appear(delayMs = 80) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "שתפו הודעה קולית מוואטסאפ",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "והטקסט יופיע כאן תוך שניות",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        Appear(delayMs = 160) {
            GlassCard {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Step(1, "בצ'אט, לחיצה ארוכה על ההודעה הקולית")
                    Step(2, "תפריט ⋮ ואז שיתוף")
                    Step(3, "בוחרים באפליקציה \"מתמלל\"")
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Appear(delayMs = 240) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "או כמה הודעות בבת אחת:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                GradientButton(onClick = onPick, modifier = Modifier.fillMaxWidth().height(58.dp)) {
                    Icon(Icons.Outlined.LibraryMusic, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("בחירה מתיקיית ההודעות הקוליות", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun Step(n: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(32.dp).background(BrandGradient, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("$n", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun formatDuration(sec: Double): String {
    val s = sec.roundToInt()
    return "%d:%02d".format(s / 60, s % 60)
}

private fun languageName(code: String?): String? = when (code?.lowercase()?.take(2)) {
    "he", "iw" -> "עברית"
    "en" -> "אנגלית"
    "ar" -> "ערבית"
    "ru" -> "רוסית"
    "fr" -> "צרפתית"
    "es" -> "ספרדית"
    else -> null
}

/** Copies text with a haptic tick; the button's icon morphs into a check for a moment. */
@Composable
private fun CopyButton(text: String, label: String, enabled: Boolean = true, modifier: Modifier = Modifier) {
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1600); copied = false } }
    GradientButton(
        onClick = {
            clipboard.setText(AnnotatedString(text))
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            copied = true
        },
        enabled = enabled,
        modifier = modifier
    ) {
        AnimatedContent(
            copied,
            transitionSpec = { (scaleIn(initialScale = 0.7f) + fadeIn()).togetherWith(scaleOut(targetScale = 0.7f) + fadeOut()) },
            label = "copy"
        ) { done ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (done) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                    contentDescription = null, modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(if (done) "הועתק!" else label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ShareButton(text: String, label: String, chooserTitle: String, enabled: Boolean = true, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    SoftButton(
        onClick = {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(send, chooserTitle))
        },
        enabled = enabled,
        modifier = modifier
    ) {
        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ResultsList(vm: MainViewModel) {
    val single = vm.items.size == 1
    val listState = rememberLazyListState()
    // Newly shared notes are appended at the end — bring them into view
    LaunchedEffect(vm.items.size) {
        if (vm.items.isNotEmpty()) listState.animateScrollToItem(vm.items.lastIndex)
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = if (single) Arrangement.Center else Arrangement.spacedBy(22.dp)
        ) {
            items(vm.items, key = { it.id }) { item ->
                Appear {
                    AnimatedContent(
                        targetState = item.state,
                        contentKey = { it::class },
                        transitionSpec = {
                            (fadeIn(tween(420)) + scaleIn(tween(420), initialScale = 0.97f))
                                .togetherWith(fadeOut(tween(160)))
                                .using(SizeTransform(clip = false))
                        },
                        label = "item"
                    ) { s ->
                        when (s) {
                            ItemState.Loading -> LoadingBubble(item.label)
                            is ItemState.Failed -> FailedBubble(s.message) { vm.retry(item.id) }
                            is ItemState.Done -> DoneItem(item, s.result, showActions = true)
                        }
                    }
                }
            }
        }

        if (!single) AllMessagesBar(vm)
    }
}

@Composable
private fun BubbleHeader(title: String, trailing: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GradientBadge(Icons.Rounded.Mic, size = 30.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        trailing()
    }
}

@Composable
private fun LoadingBubble(label: String?) {
    val sweep = rememberInfiniteTransition(label = "shimmer").animateFloat(
        -0.2f, 1.6f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "sweep"
    )
    Bubble {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            BubbleHeader("מתמלל…") {
                Waveform(active = true, modifier = Modifier.height(26.dp), bars = 9, barWidth = 4.dp, spacing = 3.dp)
            }
            ShimmerLine(1f, sweep)
            ShimmerLine(0.92f, sweep)
            ShimmerLine(0.6f, sweep)
            if (label != null) MetaChip(label, Icons.Outlined.CalendarToday)
        }
    }
}

@Composable
private fun FailedBubble(message: String, onRetry: () -> Unit) {
    Bubble(color = MaterialTheme.colorScheme.errorContainer) {
        Column {
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Outlined.ErrorOutline, contentDescription = "שגיאה", tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(10.dp))
                Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onErrorContainer)
            }
            Spacer(Modifier.height(14.dp))
            SoftButton(onClick = onRetry) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("נסה שוב")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DoneItem(item: Item, result: Transcript, showActions: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Bubble {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BubbleHeader("הודעה קולית") {
                    result.durationSec?.let { MetaChip(formatDuration(it), Icons.Outlined.Schedule) }
                }
                SelectionContainer {
                    Text(
                        result.text,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 19.sp,
                            lineHeight = 32.sp,
                            textDirection = TextDirection.Content
                        )
                    )
                }
                val date = item.label
                val lang = languageName(result.language)
                if (date != null || lang != null) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        date?.let { MetaChip(it, Icons.Outlined.CalendarToday) }
                        lang?.let { MetaChip(it, Icons.Outlined.Translate) }
                    }
                }
            }
        }
        if (showActions) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CopyButton(result.text, "העתקה", modifier = Modifier.weight(1f).height(54.dp))
                ShareButton(result.text, "שיתוף", "שיתוף התמלול", modifier = Modifier.weight(1f).height(54.dp))
            }
        }
    }
}

/** Floating panel shown when several voice notes were shared: progress + copy/share all as one text. */
@Composable
fun AllMessagesBar(vm: MainViewModel) {
    val texts = vm.items.mapNotNull { (it.state as? ItemState.Done)?.result?.text }
    val pending = vm.items.count { it.state is ItemState.Loading }
    val total = vm.items.size
    val all = texts.joinToString("\n\n")
    val progress by animateFloatAsState(
        if (total == 0) 0f else (total - pending).toFloat() / total,
        tween(600, easing = FastOutSlowInEasing), label = "progress"
    )

    GlassCard(
        modifier = Modifier.navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 10.dp, top = 4.dp)
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MetaChip("$total הודעות", Icons.Outlined.Forum)
                Spacer(Modifier.width(10.dp))
                Text(
                    if (pending > 0) "מתמלל עוד $pending…" else "אפשר לשתף עוד מוואטסאפ",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(pending > 0, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CopyButton(all, "העתקת הכול", enabled = pending == 0 && texts.isNotEmpty(), modifier = Modifier.weight(1f).height(54.dp))
                ShareButton(all, "שיתוף הכול", "שיתוף כל התמלולים", enabled = pending == 0 && texts.isNotEmpty(), modifier = Modifier.weight(1f).height(54.dp))
            }
        }
    }
}
