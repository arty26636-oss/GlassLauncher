package com.example.glass

import android.content.*
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

data class App(val name: String, val icon: ImageBitmap, val mono: ImageBitmap?, val component: ComponentName)

// слои рисуются без системной маски, чтобы форму задавал лаунчер
private fun render(vararg layers: Drawable): ImageBitmap {
    val bitmap = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    layers.forEach { it.setBounds(-36, -36, 180, 180); it.draw(canvas) }
    return bitmap.asImageBitmap()
}

private fun legacy(icon: Drawable): ImageBitmap {
    val bitmap = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.WHITE)
    icon.setBounds(22, 22, 122, 122)
    icon.draw(canvas)
    return bitmap.asImageBitmap()
}

fun loadApps(c: Context): List<App> {
    val pm = c.packageManager
    val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(query, 0)
        .filter { it.activityInfo.packageName != c.packageName }
        .map {
            val drawable = it.loadIcon(pm)
            val adaptive = drawable as? AdaptiveIconDrawable
            val icon = if (adaptive != null) render(*listOfNotNull(adaptive.background, adaptive.foreground).toTypedArray())
                else legacy(drawable)
            val mono = if (Build.VERSION.SDK_INT >= 33) adaptive?.monochrome?.let { m -> render(m) } else null
            App(it.loadLabel(pm).toString(), icon, mono,
                ComponentName(it.activityInfo.packageName, it.activityInfo.name))
        }
        .sortedBy { it.name.lowercase() }
}

fun launch(c: Context, app: App) = runCatching {
    c.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        .setComponent(app.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

class Prefs(c: Context) {
    private val p = c.getSharedPreferences("glass", Context.MODE_PRIVATE)
    var wallpaper by saved("wall", 0f)
    var blur by saved("blur", 24f)
    var stretch by saved("stretch", 2.2f)
    var size by saved("size", 110f)
    var weight by saved("weight", 200f)
    var color by saved("color", 0f)
    var speed by saved("speed", 1f)
    var iconShape by saved("iconShape", 2f)
    var iconColor by saved("iconColor", 1f)
    var photo by mutableStateOf(p.getString("photo", null))
        private set
    fun choosePhoto(uri: String?) { photo = uri; p.edit().putString("photo", uri).apply() }

    var pin by mutableStateOf(p.getString("pin", null))
        private set
    private var fails = 0
    private fun hash(v: String) = java.security.MessageDigest.getInstance("SHA-256")
        .digest("glass:$v".toByteArray()).joinToString("") { "%02x".format(it) }
    fun savePin(v: String?) { pin = v?.let { hash(it) }; p.edit().putString("pin", pin).apply() }
    fun checkPin(v: String) = (hash(v) == pin).also { if (it) fails = 0 }
    fun fail() = ++fails % 5 == 0

    private fun saved(key: String, def: Float) = object {
        val state = mutableFloatStateOf(p.getFloat(key, def))
        operator fun getValue(t: Any?, prop: kotlin.reflect.KProperty<*>) = state.floatValue
        operator fun setValue(t: Any?, prop: kotlin.reflect.KProperty<*>, v: Float) {
            state.floatValue = v; p.edit().putFloat(key, v).apply()
        }
    }
}
