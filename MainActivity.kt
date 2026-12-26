package com.example.glass

import android.content.*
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
        val prefs = Prefs(this)
        setContent {
            MaterialTheme(colorScheme = dynamicDarkColorScheme(this)) {
                BackHandler { page = Page.Home }
                // список грузится в фоне, чтобы анимации не тормозили
                val apps by produceState(emptyList<App>(), locked) {
                    value = withContext(Dispatchers.IO) { loadApps(this@MainActivity) }
                }
                Wallpaper(prefs)
                Home(prefs, apps) { page = it }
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
            }
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); page = Page.Home }
    override fun onDestroy() { unregisterReceiver(screenOff); super.onDestroy() }
}

enum class Page { Home, Drawer, Settings }
