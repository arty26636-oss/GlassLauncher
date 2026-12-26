package com.example.glass

import android.content.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

data class App(val name: String, val icon: ImageBitmap, val component: ComponentName)

fun loadApps(c: Context): List<App> {
    val pm = c.packageManager
    val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(query, 0)
        .filter { it.activityInfo.packageName != c.packageName }
        .map { App(it.loadLabel(pm).toString(), it.loadIcon(pm).toBitmap(144, 144).asImageBitmap(),
            ComponentName(it.activityInfo.packageName, it.activityInfo.name)) }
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
