package com.example.glass

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun Clock(prefs: Prefs, scale: Float = 1f) {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(1000) } }
    val color = listOf(Color.White, MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary, Color(0xFFFFD166))[prefs.color.toInt()]
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
    val weight = prefs.weight.toInt()
    // контуры цифр растягиваются под нужную высоту и режут стекло по форме
    val shape = remember(time, weight) {
        val paint = android.graphics.Paint().apply {
            textSize = 1000f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.create(
                "sans-serif-condensed", android.graphics.Typeface.NORMAL), weight, false)
        }
        val source = android.graphics.Path()
        paint.getTextPath(time, 0, time.length, 0f, 0f, source)
        val bounds = android.graphics.RectF()
        source.computeBounds(bounds, true)
        GenericShape { size, _ ->
            val matrix = android.graphics.Matrix()
            matrix.setRectToRect(bounds, android.graphics.RectF(0f, 0f, size.width, size.height),
                android.graphics.Matrix.ScaleToFit.FILL)
            val path = android.graphics.Path(source)
            path.transform(matrix)
            addPath(path.asComposePath())
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(SimpleDateFormat("EE d MMM", Locale.getDefault()).format(now), color = Color.White,
            fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Glass(prefs, Modifier.fillMaxWidth(prefs.size / 140f).height((150 * prefs.stretch * scale).dp),
            shape = shape, tint = color.copy(alpha = .45f)) {}
    }
}

@Composable
fun LockScreen(prefs: Prefs, unlock: () -> Unit) {
    var drag by remember { mutableFloatStateOf(0f) }
    var keypad by remember { mutableStateOf(false) }
    val tryUnlock = { if (prefs.pin == null) unlock() else keypad = true }
    Box(Modifier.fillMaxSize().pointerInput(Unit) {
        detectVerticalDragGestures(onDragStart = { drag = 0f }, onDragEnd = { if (drag < -150) tryUnlock() }) { _, d -> drag += d }
    }) {
        Wallpaper(prefs)
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp)); Clock(prefs); Spacer(Modifier.weight(1f))
            Glass(prefs, Modifier.clickable { tryUnlock() }) {
                Text("Смахните вверх", Modifier.padding(28.dp, 14.dp), color = Color.White)
            }
        }
        if (keypad) PinPad(prefs, unlock) { keypad = false }
    }
}

@Composable
fun AppIcon(app: App) {
    val context = LocalContext.current
    Column(Modifier.clickable { launch(context, app) }.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(app.icon, app.name, Modifier.size(56.dp).clip(CircleShape))
        Text(app.name, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Home(prefs: Prefs, apps: List<App>, open: (Page) -> Unit) {
    var drag by remember { mutableFloatStateOf(0f) }
    Column(Modifier.fillMaxSize()
        .pointerInput(Unit) { detectTapGestures(onLongPress = { open(Page.Settings) }) }
        .pointerInput(Unit) {
            detectVerticalDragGestures(onDragStart = { drag = 0f }, onDragEnd = { if (drag < -120) open(Page.Drawer) }) { _, d -> drag += d }
        }
        .systemBarsPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Clock(prefs)
        Spacer(Modifier.weight(1f))
        Text("Вверх: приложения. Долгое нажатие: настройки", color = Color.White, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        Glass(prefs, Modifier.fillMaxWidth(), 36.dp) {
            Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                apps.sortedByDescending { a ->
                    listOf("dialer", "messag", "chrome", "camera").any { it in a.component.packageName }
                }.take(4).forEach { Box(Modifier.weight(1f), Alignment.Center) { AppIcon(it) } }
            }
        }
    }
}

@Composable
fun Drawer(prefs: Prefs, apps: List<App>, close: () -> Unit) {
    var query by remember { mutableStateOf("") }
    Glass(prefs, Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }, 0.dp) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(12.dp)) {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("Поиск") }, singleLine = true)
            LazyVerticalGrid(GridCells.Fixed(4), Modifier.weight(1f).padding(top = 12.dp)) {
                items(apps.filter { it.name.contains(query, true) }) { AppIcon(it) }
            }
            TextButton(close, Modifier.align(Alignment.CenterHorizontally)) { Text("Закрыть") }
        }
    }
}

@Composable
fun Settings(prefs: Prefs, onLock: () -> Unit) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            prefs.choosePhoto(uri.toString())
        }
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.verticalScroll(rememberScrollState()).systemBarsPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Настройки", style = MaterialTheme.typography.headlineLarge)
            Text("Обои")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                walls.forEachIndexed { i, c ->
                    Box(Modifier.size(64.dp).clip(CircleShape).background(Brush.linearGradient(c))
                        .clickable { prefs.choosePhoto(null); prefs.wallpaper = i.toFloat() })
                }
            }
            Button({ picker.launch(arrayOf("image/*")) }) { Text("Выбрать своё фото") }
            Setting("Размытие стекла", prefs.blur, 4f..50f) { prefs.blur = it }
            Text("Свои часы")
            Box(Modifier.fillMaxWidth(), Alignment.Center) { Glass(prefs, Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().padding(12.dp), Alignment.Center) { Clock(prefs, .5f) }
            } }
            Setting("Высота цифр", prefs.stretch, 1.2f..2.8f) { prefs.stretch = it }
            Setting("Размер", prefs.size, 80f..140f) { prefs.size = it }
            Setting("Толщина", prefs.weight, 100f..900f) { prefs.weight = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Белый", "Тема", "Акцент", "Золото").forEachIndexed { i, n ->
                    FilterChip(prefs.color.toInt() == i, { prefs.color = i.toFloat() }, { Text(n) })
                }
            }
            PinSettings(prefs)
            Button(onLock) { Text("Показать экран блокировки") }
            OutlinedButton({ context.startActivity(Intent(android.provider.Settings.ACTION_HOME_SETTINGS)) }) {
                Text("Сделать лаунчером по умолчанию")
            }
        }
    }
}

@Composable
fun Setting(name: String, value: Float, range: ClosedFloatingPointRange<Float>, set: (Float) -> Unit) {
    Column { Text(name); Slider(value, set, valueRange = range) }
}

@Composable
fun PinPad(prefs: Prefs, unlock: () -> Unit, cancel: () -> Unit) {
    var input by remember { mutableStateOf("") }
    var wait by remember { mutableIntStateOf(0) }
    LaunchedEffect(wait) { if (wait > 0) { delay(1000); wait-- } }
    Glass(prefs, Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }, 0.dp) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (wait > 0) "Подождите $wait с" else "Введите PIN", color = Color.White, fontSize = 22.sp)
            Text("●".repeat(input.length) + "○".repeat(4 - input.length), color = Color.White, fontSize = 28.sp)
            listOf("123", "456", "789", "×0⌫").forEach { row ->
                Row {
                    row.forEach { key ->
                        TextButton({
                            when {
                                key == '×' -> cancel()
                                key == '⌫' -> input = input.dropLast(1)
                                wait == 0 && input.length < 4 -> {
                                    input += key
                                    if (input.length == 4) {
                                        if (prefs.checkPin(input)) unlock() else wait = 30.takeIf { prefs.fail() } ?: 0
                                        input = ""
                                    }
                                }
                            }
                        }, Modifier.size(88.dp)) { Text(key.toString(), color = Color.White, fontSize = 30.sp) }
                    }
                }
            }
        }
    }
}

@Composable
fun PinSettings(prefs: Prefs) {
    var value by remember { mutableStateOf("") }
    OutlinedTextField(value, { new -> value = new.filter { it in '0'..'9' }.take(4) },
        label = { Text(if (prefs.pin == null) "Новый PIN (4 цифры)" else "Сменить PIN") }, singleLine = true,
        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
    Button({ prefs.savePin(value); value = "" }, enabled = value.length == 4) { Text("Сохранить PIN") }
    if (prefs.pin != null) TextButton({ prefs.savePin(null) }) { Text("Убрать PIN") }
}
