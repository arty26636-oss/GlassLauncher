package com.example.glass

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.*
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import android.os.Bundle
import androidx.activity.*
import androidx.activity.compose.*
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var locked by mutableStateOf(true)
    private var page by mutableStateOf(Page.Home)
    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) { locked = true; page = Page.Home }
    }

    private val host by lazy { AppWidgetHost(applicationContext, 1) }
    private val widgetPrefs by lazy { getSharedPreferences("widgets", Context.MODE_PRIVATE) }
    private var widgetIds by mutableStateOf(listOf<Int>())
    private var pending = -1

    private fun saveWidgets(ids: List<Int>) {
        widgetIds = ids
        widgetPrefs.edit().putString("ids", ids.joinToString(",")).apply()
    }

    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val id = result.data?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending) ?: pending
        if (result.resultCode == RESULT_OK && id != -1) {
            saveWidgets(widgetIds + id)
            if (AppWidgetManager.getInstance(this).getAppWidgetInfo(id)?.configure != null)
                runCatching { host.startAppWidgetConfigureActivityForResult(this, id, 0, 100, null) }
        } else if (id != -1) host.deleteAppWidgetId(id)
    }

    private fun addWidget() {
        pending = host.allocateAppWidgetId()
        runCatching {
            picker.launch(Intent(AppWidgetManager.ACTION_APPWIDGET_PICK)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending))
        }.onFailure { Toast.makeText(this, "Телефон не открыл список виджетов", Toast.LENGTH_LONG).show() }
    }

    override fun onStart() { super.onStart(); runCatching { host.startListening() } }
    override fun onStop() { super.onStop(); runCatching { host.stopListening() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
        val prefs = Prefs(this)
        widgetIds = widgetPrefs.getString("ids", "")!!.split(",").mapNotNull { it.toIntOrNull() }
        setContent {
            MaterialTheme(colorScheme = dynamicDarkColorScheme(this)) {
                BackHandler { page = Page.Home }
                // список грузится в фоне, чтобы анимации не тормозили
                val apps by produceState(emptyList<App>(), locked) {
                    value = withContext(Dispatchers.IO) { loadApps(this@MainActivity) }
                }
                Wallpaper(prefs)
                Home(prefs, apps, { page = it }, widgetIds.isNotEmpty(), ::addWidget,
                    { widgetIds.forEach { host.deleteAppWidgetId(it) }; saveWidgets(emptyList()) }) {
                    widgetIds.forEach { id ->
                        val info = AppWidgetManager.getInstance(this@MainActivity).getAppWidgetInfo(id)
                        if (info != null) key(id) {
                            val height = (info.minHeight / resources.displayMetrics.density).coerceIn(100f, 220f)
                            AndroidView({ host.createView(it, id, info) }, Modifier.fillMaxWidth().height(height.dp))
                        }
                    }
                }
                AnimatedVisibility(page == Page.Drawer,
                    enter = slideInVertically(tween(260)) { it / 3 } + fadeIn(tween(180)),
                    exit = slideOutVertically(tween(200)) { it / 3 } + fadeOut(tween(150))
                ) { Drawer(prefs, apps) { page = Page.Home } }
                AnimatedVisibility(page == Page.Settings,
                    enter = scaleIn(tween(240), 0.92f) + fadeIn(tween(180)),
                    exit = scaleOut(tween(180), 0.92f) + fadeOut(tween(150))
                ) { Settings(prefs, onLock = { locked = true; page = Page.Home }) }
                AnimatedVisibility(locked, enter = fadeIn(tween(150)),
                    exit = slideOutVertically(tween(300)) { -it } + fadeOut(tween(300))
                ) { LockScreen(prefs) { locked = false } }
                var intro by remember { mutableStateOf(!widgetPrefs.getBoolean("intro", false)) }
                if (intro) Welcome { intro = false; widgetPrefs.edit().putBoolean("intro", true).apply() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); page = Page.Home }
    override fun onDestroy() { unregisterReceiver(screenOff); super.onDestroy() }
}

enum class Page { Home, Drawer, Settings }
