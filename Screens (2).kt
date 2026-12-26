package com.example.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
    var minute by remember { mutableLongStateOf(System.currentTimeMillis() / 60000) }
    LaunchedEffect(Unit) { while (true) { minute = System.currentTimeMillis() / 60000; delay(1000) } }
    val now = Date(minute * 60000)
    val color = listOf(Color.White, MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary, Color(0xFFFFD166))[prefs.color.toInt()]
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
    val weight = prefs.weight
    val shape = remember(time, weight) { digitsShape(time, weight) }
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

val shapeNames = listOf("Круг", "Квадрат", "Солнце", "Печенька", "Цветок", "Клевер", "Арка")

fun wavy(waves: Int, depth: Float) = GenericShape { size, _ ->
    for (i in 0..180) {
        val a = i * 2 * Math.PI / 180
        val r = 1 - depth + depth * kotlin.math.cos(a * waves)
        val x = (size.width / 2 * (1 + r * kotlin.math.cos(a))).toFloat()
        val y = (size.height / 2 * (1 + r * kotlin.math.sin(a))).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

val iconShapes: List<Shape> = listOf(CircleShape, RoundedCornerShape(30), wavy(8, .06f), wavy(12, .04f),
    wavy(8, .12f), wavy(4, .12f), RoundedCornerShape(50, 50, 18, 18))

val colorNames = listOf("Оригинал", "Material You", "Зелёные", "Синие", "Розовые", "Оранжевые", "Разные")
private val tones = listOf(Color(0xFF0D3B1E) to Color(0xFFB8F2C0), Color(0xFF0A2A5E) to Color(0xFFBBD6FF),
    Color(0xFF5C1138) to Color(0xFFFFC6E0), Color(0xFF5A2A00) to Color(0xFFFFD3A6))

@Composable
fun IconImage(app: App, prefs: Prefs, size: Dp) {
    val style = prefs.iconColor.toInt()
    val (dark, light) = when (style) {
        1 -> MaterialTheme.colorScheme.onPrimaryContainer.let { MaterialTheme.colorScheme.primaryContainer to it }
        6 -> tones[app.name.hashCode().mod(tones.size)]
        else -> tones[(style - 2).coerceIn(0, 3)]
    }
    // для Material You тёмная тема: тёмная подложка, светлый значок
    val plate = if (style == 1) dark else light
    val ink = if (style == 1) light else dark
    Box(Modifier.size(size).clip(iconShapes[prefs.iconShape.toInt()]).background(plate)) {
        val mono = app.mono
        if (style != 0 && mono != null) Image(mono, app.name, Modifier.fillMaxSize(), colorFilter = ColorFilter.tint(ink))
        else Image(app.icon, app.name, Modifier.fillMaxSize(), colorFilter = if (style == 0) null else duotone(dark, light))
    }
}

private fun duotone(from: Color, to: Color): ColorFilter {
    fun row(a: Float, b: Float) = floatArrayOf((b - a) * .299f, (b - a) * .587f, (b - a) * .114f, 0f, a * 255)
    return ColorFilter.colorMatrix(ColorMatrix(row(from.red, to.red) + row(from.green, to.green) +
        row(from.blue, to.blue) + floatArrayOf(0f, 0f, 0f, 1f, 0f)))
}

// приложение, которое сейчас открывается, и центр его иконки
var launching by mutableStateOf<Pair<App, Offset>?>(null)

@Composable
fun AppIcon(app: App, prefs: Prefs) {
    var center by remember { mutableStateOf(Offset.Zero) }
    Column(Modifier.clickable { if (launching == null) launching = app to center }.padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.onGloballyPositioned { center = it.boundsInRoot().center }) { IconImage(app, prefs, 58.dp) }
        Text(app.name, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun LaunchAnimation(prefs: Prefs) {
    val (app, from) = launching ?: return
    val context = LocalContext.current
    val progress = remember { Animatable(0f) }
    var screen by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(app) {
        progress.animateTo(1f, tween((650 / prefs.speed).toInt(), easing = FastOutSlowInEasing))
        launch(context, app)
        delay(500)
        launching = null
    }
    Box(Modifier.fillMaxSize().onSizeChanged { screen = it }
        .pointerInput(Unit) { detectTapGestures { } }
        .drawBehind { drawRect(Color.Black.copy(alpha = .75f * progress.value)) }) {
        Box(Modifier.graphicsLayer {
            val p = progress.value
            // из места нажатия в центр экрана, с оборотом и приближением
            translationX = from.x + (screen.width / 2f - from.x) * p - size.width / 2
            translationY = from.y + (screen.height / 2f - from.y) * p - size.height / 2
            scaleX = 1f + 3f * p
            scaleY = scaleX
            rotationZ = 360f * p
            alpha = if (screen == IntSize.Zero) 0f else 1f
        }) { IconImage(app, prefs, 58.dp) }
    }
}

@Composable
fun IconSettings(prefs: Prefs) {
    Text("Форма иконок")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        iconShapes.forEachIndexed { i, shape ->
            Column(Modifier.clickable { prefs.iconShape = i.toFloat() }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(56.dp).clip(shape).background(
                    if (prefs.iconShape.toInt() == i) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant))
                Text(shapeNames[i], fontSize = 12.sp)
            }
        }
    }
    Text("Цвет иконок")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        colorNames.forEachIndexed { i, n ->
            FilterChip(prefs.iconColor.toInt() == i, { prefs.iconColor = i.toFloat() }, { Text(n) })
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Home(prefs: Prefs, apps: List<App>, open: (Page) -> Unit, hasWidgets: Boolean,
         addWidget: () -> Unit, clearWidgets: () -> Unit, widgets: @Composable () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var drag by remember { mutableFloatStateOf(0f) }
    Column(Modifier.fillMaxSize()
        .pointerInput(Unit) { detectTapGestures(onLongPress = { menu = true }, onTap = { menu = false }) }
        .pointerInput(Unit) {
            detectVerticalDragGestures(onDragStart = { drag = 0f }, onDragEnd = { if (drag < -120) open(Page.Drawer) }) { _, d -> drag += d }
        }
        .systemBarsPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (menu) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ menu = false; open(Page.Settings) }) { Text("Настройки") }
            Button({ menu = false; addWidget() }) { Text("Виджеты") }
            if (hasWidgets) TextButton({ menu = false; clearWidgets() }) { Text("Убрать", color = Color.White) }
        }
        Clock(prefs, if (hasWidgets) .65f else 1f)
        Column(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp).clipToBounds()) { widgets() }
        Glass(prefs, Modifier.fillMaxWidth(), 36.dp) {
            Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                apps.sortedByDescending { a ->
                    listOf("dialer", "messag", "chrome", "camera").any { it in a.component.packageName }
                }.take(4).forEach { Box(Modifier.weight(1f), Alignment.Center) { AppIcon(it, prefs) } }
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
                items(apps.filter { it.name.contains(query, true) }) { AppIcon(it, prefs) }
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
            Text("Скорость анимаций: ×%.1f".format(prefs.speed))
            Slider(prefs.speed, { prefs.speed = it }, valueRange = .5f..2.5f)
            IconSettings(prefs)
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

fun digitsShape(time: String, weight: Float) = GenericShape { size, _ ->
    val stroke = size.width * (0.028f + weight / 900f * 0.035f)
    val gap = size.width * 0.04f
    val colon = stroke
    val w = (size.width - colon - gap * 4) / 4
    val lines = android.graphics.Path()
    val dots = android.graphics.Path()
    var x = 0f
    time.forEach { c ->
        if (c == ':') {
            dots.addCircle(x + colon / 2, size.height * .36f, colon / 2, android.graphics.Path.Direction.CW)
            dots.addCircle(x + colon / 2, size.height * .64f, colon / 2, android.graphics.Path.Direction.CW)
            x += colon + gap
        } else {
            val l = x + stroke / 2; val r = x + w - stroke / 2; val m = (l + r) / 2
            val t = stroke / 2; val b = size.height - stroke / 2; val h = size.height / 2
            val k = (r - l) / 2
            fun move(px: Float, py: Float) = lines.moveTo(px, py)
            fun line(px: Float, py: Float) = lines.lineTo(px, py)
            fun arc(top: Float, bottom: Float, start: Float, sweep: Float, jump: Boolean = false) =
                lines.arcTo(l, top, r, bottom, start, sweep, jump)
            when (c) {
                '0' -> lines.addRoundRect(l, t, r, b, k, k, android.graphics.Path.Direction.CW)
                '1' -> { move(l, t + k); line(m + k / 2, t); line(m + k / 2, b) }
                '2' -> { arc(t, t + 2 * k, 180f, 210f, true); line(l, b); line(r, b) }
                '3' -> { arc(t, h, 200f, 250f, true); arc(h, b, 270f, 250f) }
                '4' -> { move(r, h * 1.3f); line(l, h * 1.3f); line(r - k / 2, t); line(r - k / 2, b) }
                '5' -> { move(r, t); line(l, t); line(l, h); line(m, h - k / 2)
                    arc(h - k / 2, b, 270f, 90f); arc(h - k / 2, b, 0f, 160f) }
                '6' -> { move(r, t + k / 2); arc(t, t + 2 * k, 330f, -150f); line(l, b - k)
                    lines.addOval(l, b - 2 * k, r, b, android.graphics.Path.Direction.CW) }
                '7' -> { move(l, t); line(r, t); line(m - k / 3, b) }
                '8' -> { lines.addRoundRect(l, t, r, h, k, k, android.graphics.Path.Direction.CW)
                    lines.addRoundRect(l, h, r, b, k, k, android.graphics.Path.Direction.CW) }
                '9' -> { lines.addOval(l, t, r, t + 2 * k, android.graphics.Path.Direction.CW)
                    move(r, t + k); line(r, b - k); arc(b - 2 * k, b, 0f, 150f) }
            }
            x += w + gap
        }
    }
    val outline = android.graphics.Path()
    android.graphics.Paint().apply {
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
    }.getFillPath(lines, outline)
    outline.fillType = android.graphics.Path.FillType.WINDING
    addPath(outline.asComposePath())
    addPath(dots.asComposePath())
}

@Composable
fun Welcome(done: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    val pages = listOf(
        "Привет!" to "Это Glass Launcher: стеклянные панели, цвета Material You, свои обои и часы.",
        "Жесты" to "Смахните вверх, чтобы открыть приложения. Зажмите экран: слева сверху появятся кнопки настроек и виджетов.",
        "Настройки" to "Там обои и фото, размытие, высота, толщина и цвет часов, PIN и выбор лаунчера по умолчанию.")
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(32.dp), verticalArrangement = Arrangement.Center) {
            Text(pages[step].first, style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(16.dp))
            Text(pages[step].second, fontSize = 18.sp)
            Spacer(Modifier.height(32.dp))
            Button({ if (step < 2) step++ else done() }, Modifier.fillMaxWidth()) {
                Text(if (step < 2) "Дальше" else "Начать")
            }
        }
    }
}
