package app.pagewalker

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.lifecycleScope
import app.pagewalker.data.Demo
import app.pagewalker.share.Card
import app.pagewalker.data.Library
import app.pagewalker.domain.Lang
import app.pagewalker.domain.Origin
import app.pagewalker.domain.tr
import app.pagewalker.ui.Root
import app.pagewalker.ui.Tab
import app.pagewalker.ui.Ui
import app.pagewalker.ui.kit.Ink
import app.pagewalker.work.PathWidget
import app.pagewalker.ui.kit.PagewalkerTheme
import app.pagewalker.ui.kit.Still
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (BuildConfig.DEMO && BuildConfig.DEMO_LANG.isNotEmpty() && AppCompatDelegate.getApplicationLocales().toLanguageTags() != BuildConfig.DEMO_LANG) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(BuildConfig.DEMO_LANG)); return
        }
        Lang.ru = resources.configuration.locales[0].language == "ru"
        Still.on = BuildConfig.SHOTS
        if (BuildConfig.DEMO && store.now().start < 0) store.replace(Demo.world(store.today(), app.library.now()))
        Ui.welcome = !store.now().settings.onboarded
        // the phone closed the app in the background while a route was being written: open it again (#4)
        if (Ui.editor == null) savedInstanceState?.getString(EDITOR)?.let { Ui.tab = Tab.SHELF; Ui.editor = it }
        val t = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(t), navigationBarStyle = SystemBarStyle.dark(t))
        setContent {
            // the light theme (#1): chosen in settings, or following the phone
            val theme = androidx.compose.runtime.produceState(store.now().settings.theme) { store.world.collect { value = it.settings.theme } }.value
            val sys = androidx.compose.foundation.isSystemInDarkTheme()
            val light = theme == 1 || (theme == 2 && !sys)
            Ink.light = light
            androidx.compose.runtime.LaunchedEffect(light) {
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).run {
                    isAppearanceLightStatusBars = light; isAppearanceLightNavigationBars = light
                }
            }
            PagewalkerTheme { Root() }
        }
        handle(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        Ui.editor?.takeIf { it.isNotEmpty() }?.let { outState.putString(EDITOR, it) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        intent ?: return
        fileOf(intent)?.let { uri -> intent.action = null; install(uri); return }
        val what = intent.getStringExtra("open") ?: return
        intent.removeExtra("open")
        if (BuildConfig.DEMO) lifecycleScope.launch { openDemo(what) }
        else if (store.now().settings.onboarded) {
            Ui.reset(); Ui.tab = Tab.PATH
            // from a stage notification: "stage:<run>:<i>"
            if (what.startsWith("stage:")) {
                val p = what.split(':')
                p.getOrNull(2)?.toIntOrNull()?.let { Ui.stage = p[1] to it }
            }
        }
    }

    /** A .pagewalk file opened from a file manager or shared from a messenger. */
    @Suppress("DEPRECATION")
    private fun fileOf(intent: Intent): Uri? = when (intent.action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else intent.getParcelableExtra(Intent.EXTRA_STREAM)
        else -> null
    }

    private fun install(uri: Uri) = lifecycleScope.launch {
        val res = withContext(Dispatchers.IO) {
            runCatching { contentResolver.openInputStream(uri)!!.use { app.library.install(it, Origin.USER) } }
                .getOrElse { Library.Result.Bad(tr("Не удалось открыть файл.", "Could not open the file.")) }
        }
        Ui.reset()
        when (res) {
            is Library.Result.Ok -> { Ui.tab = Tab.SHELF; Ui.book = res.route.id; Ui.say(tr("Маршрут на полке", "The route is on your shelf")) }
            is Library.Result.Bad -> Ui.say(res.why)
        }
    }

    /**
     * Demo builds only, for screenshots:
     * `--es open path|shelf|ticket|book:<id>|stage:<run>:<i>|formular:<run>|settings|welcome|editor|editor:<id>`.
     */
    private suspend fun openDemo(what: String) {
        delay(1500)
        val arg = what.substringAfter(':', "")
        Ui.reset()
        Ui.welcome = false
        when (what.substringBefore(':')) {
            "path" -> Ui.tab = Tab.PATH
            "shelf" -> Ui.tab = Tab.SHELF
            "ticket" -> Ui.tab = Tab.TICKET
            "book" -> { Ui.tab = Tab.SHELF; Ui.book = arg }
            "stage" -> { Ui.tab = Tab.PATH; Ui.stage = arg.substringBefore(':') to (arg.substringAfter(':').toIntOrNull() ?: 0) }
            "formular" -> { Ui.tab = Tab.TICKET; Ui.formular = arg.ifEmpty { "r2" } }
            "settings" -> { Ui.tab = Tab.TICKET; Ui.settings = true }
            "welcome" -> Ui.welcome = true
            "map" -> { Ui.tab = Tab.PATH; Ui.map = arg.ifEmpty { "r2" } }
            "editor" -> { Ui.tab = Tab.SHELF; Ui.editor = arg }
            "diary" -> { Ui.tab = Tab.TICKET; Ui.diary = true }
            "widget" -> withContext(Dispatchers.Default) {
                // the widget's preview for the picker: 4 × 2 cells
                val (bmp, _) = PathWidget.picture(this@MainActivity, 300, 150)
                java.io.File(getExternalFilesDir(null), "widget.png").outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            }
            "hints" -> { store.settings { it.copy(hints = emptySet()) }; Ui.tab = Tab.PATH }
            "postcard" -> {
                Ui.tab = Tab.TICKET
                Ui.postcard = when {
                    arg == "diary" || arg.isEmpty() -> Card.Diary
                    arg.startsWith("finish") -> Card.Finish(arg.substringAfter(':', "r1"))
                    else -> Card.Stage(arg.substringBefore(':'), arg.substringAfter(':').toIntOrNull() ?: 0)
                }
            }
        }
    }
}

/** Switches the app language: "" follows the phone, "ru" or "en" pins it. */
fun setLanguage(tag: String) = AppCompatDelegate.setApplicationLocales(if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))
fun currentLanguage(): String = AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')

/** Saved state: the route being written when the phone closed the app. */
private const val EDITOR = "editor"
