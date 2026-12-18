package app.pagewalker.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pagewalker.BuildConfig
import app.pagewalker.app
import app.pagewalker.data.Backup
import app.pagewalker.currentLanguage
import app.pagewalker.domain.World
import app.pagewalker.domain.tr
import app.pagewalker.setLanguage
import app.pagewalker.ui.kit.Caption
import app.pagewalker.ui.kit.Gap
import app.pagewalker.ui.kit.Glyph
import app.pagewalker.ui.kit.IconButton
import app.pagewalker.ui.kit.Ink
import app.pagewalker.ui.kit.Paper
import app.pagewalker.ui.kit.QuietButton
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import app.pagewalker.ui.kit.MainButton
import app.pagewalker.ui.kit.PaperSheet
import app.pagewalker.ui.kit.Rule
import app.pagewalker.ui.kit.TextAction
import app.pagewalker.ui.kit.Type
import app.pagewalker.work.HealthSteps
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun SettingsScreen(w: World) {
    val ctx = LocalContext.current
    val app = ctx.app
    val store = app.store
    val scope = rememberCoroutineScope()
    val s = w.settings
    val themes = listOf(tr("Тёмное", "Dark"), tr("Светлое", "Light"), tr("Как в телефоне", "As the phone"))
    var refresh by remember { mutableIntStateOf(0) }
    var hcAllowed by remember { mutableStateOf(false) }
    LaunchedEffect(refresh) { hcAllowed = runCatching { app.health.allowed() }.getOrDefault(false) }

    val motion = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val notes = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    var sheet by remember { mutableStateOf<String?>(null) }
    // watches and bands on: from a week back, and the steps read at once (#19)
    fun useHealth() {
        store.settings { it.copy(healthFrom = maxOf(w.start, LocalDate.now().minusDays(6).toEpochDay())) }
        scope.launch { runCatching { app.sync() }; refresh++ }
        sheet = "health"
    }
    // some phones give back nothing from the dialog when the steps were allowed already: ask Health Connect itself
    val hc = rememberLauncherForActivityResult(HealthSteps.requestContract()) { granted ->
        scope.launch {
            val ok = HealthSteps.READ in granted || runCatching { app.health.allowed() }.getOrDefault(false)
            if (ok) useHealth() else Ui.say(tr("Health Connect не дал доступ к шагам. Разрешите «Книгоходцам» чтение шагов в настройках Health Connect.",
                "Health Connect gave no access to steps. Allow Pagewalker to read steps in Health Connect's settings."))
            refresh++
        }
    }
    // the whole walker in one zip: steps, formulars, your own and downloaded routes, drafts (#17)
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { ctx.contentResolver.openOutputStream(uri)?.use { Backup.write(ctx, store.export(), it) } ?: error("no stream") }.isSuccess
            }
            Ui.say(if (ok) tr("Копия сохранена.", "Backup saved.") else tr("Не получилось сохранить.", "Couldn't save."))
        }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val u = runCatching { ctx.contentResolver.openInputStream(uri)?.use { Backup.read(ctx, it) } }.getOrNull()
                if (u == null || !store.import(u.world)) { u?.files?.deleteRecursively(); false }
                else { Backup.moveIn(ctx, u); app.library.reload(); app.drafts.reload(); true }
            }
            Ui.say(if (ok) tr("Всё восстановлено.", "Everything is restored.") else tr("Это не файл копии.", "That's not a backup file."))
        }
    }
    val go = { url: String -> runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }; Unit }

    var pick by remember { mutableStateOf<String?>(null) }
    val tags = listOf("", "ru", "en")
    val langs = listOf(tr("Как в телефоне", "As the phone"), "Русский", "English")

    Paper {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(Glyph.BACK, tr("Назад", "Back")) { Ui.settings = false }
                Text(tr("Настройки", "Settings"), style = Type.head)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                Section(tr("Шаги", "Steps"))
                val sensorOk = app.sensor.allowed.also { refresh }
                Line(tr("Шагомер телефона", "Phone step counter"),
                    when {
                        !app.sensor.present -> tr("нет в телефоне", "none")
                        sensorOk -> tr("считает", "counting")
                        else -> tr("разрешить", "allow")
                    }, warn = app.sensor.present && !sensorOk) {
                    if (app.sensor.present && !sensorOk && Build.VERSION.SDK_INT >= 29) motion.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                }
                val hcOn = hcAllowed && s.healthFrom >= 0
                Line(tr("Часы и браслеты", "Watches and bands"),
                    when {
                        hcOn -> tr("подключены", "connected")
                        app.health.available -> tr("подключить", "connect")
                        app.health.installable -> tr("обновить", "update")
                        else -> tr("недоступно", "not available")
                    }) {
                    when {
                        hcOn -> sheet = "health"
                        hcAllowed -> useHealth()
                        app.health.available -> hc.launch(app.health.permissions())
                        app.health.installable -> runCatching { ctx.startActivity(app.health.storeIntent()) }
                    }
                }
                Toggle(tr("Считать в фоне", "Count in the background"), s.background) { v -> store.settings { it.copy(background = v) } }
                if (s.background) Toggle(tr("Расстояние в шторке", "Distance in the shade"), s.liveNote) { v -> store.settings { it.copy(liveNote = v) } }
                Line(tr("Рост и шаг", "Height and stride"), "${s.height} " + tr("см", "cm")) { sheet = "height" }

                Section(tr("Приложение", "The app"))
                Line(tr("Язык", "Language"), langs[tags.indexOf(currentLanguage()).coerceAtLeast(0)]) { pick = "lang" }
                Line(tr("Оформление", "Look"), themes[s.theme.coerceIn(0, 2)].lowercase()) { pick = "theme" }
                Line(tr("Расстояния", "Distances"), if (s.miles) tr("мили", "miles") else tr("километры", "kilometres")) { pick = "units" }
                Toggle(tr("Уведомлять об этапах", "Tell me about new stages"), s.notify) { v ->
                    store.settings { it.copy(notify = v) }
                    if (v && Build.VERSION.SDK_INT >= 33) notes.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                Line(tr("Резервная копия", "Backup"), "") { sheet = "backup" }
                Line(tr("Показать подсказки заново", "Show the hints again"), "") {
                    store.settings { it.copy(hints = emptySet()) }
                    Ui.say(tr("Подсказки снова появятся на экранах.", "The hints will show again."))
                }

                Section(tr("Ещё", "More"))
                Line(tr("Шаги теряются?", "Steps getting lost?"), "") { sheet = "battery" }
                Line(tr("Сообщество и поддержка", "Community and support"), "") { sheet = "community" }
                Line(tr("О приложении", "About"), "v${BuildConfig.VERSION_NAME}") { sheet = "about" }
                if (BuildConfig.DEBUG || BuildConfig.DEMO) {
                    Gap(14.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuietButton("+1000", Modifier.weight(1f)) { store.addSteps(1000) }
                        QuietButton("+10000", Modifier.weight(1f)) { store.addSteps(10000) }
                    }
                }
                Gap(40.dp)
            }
        }
    }

    // the choices, as short dialogs
    when (pick) {
        "lang" -> PickDialog(tr("Язык", "Language"), langs, tags.indexOf(currentLanguage()).coerceAtLeast(0), { pick = null }) { setLanguage(tags[it]) }
        "theme" -> PickDialog(tr("Оформление", "Look"), themes, s.theme.coerceIn(0, 2), { pick = null }) { i -> store.settings { it.copy(theme = i) } }
        "units" -> PickDialog(tr("Расстояния", "Distances"), listOf(tr("Километры", "Kilometres"), tr("Мили", "Miles")), if (s.miles) 1 else 0, { pick = null }) { i ->
            store.settings { it.copy(miles = i == 1) }
        }
    }

    // the rarer things, each in its own small sheet
    sheet?.let { which ->
        PaperSheet({ sheet = null }) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 18.dp)) {
                when (which) {
                    "height" -> {
                        Text(tr("Рост и шаг", "Height and stride"), style = Type.head)
                        Text(tr("По росту считается длина шага, а по ней – километры.", "Your height gives the stride, and the stride gives the kilometres."), style = Type.small)
                        Gap(16.dp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            QuietButton("−", Modifier.width(64.dp)) { store.settings { it.copy(height = (it.height - 1).coerceAtLeast(100)) } }
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${s.height} " + tr("см", "cm"), style = Type.title)
                                Text(tr("шаг ${(s.stride * 100).toInt()} см", "stride ${(s.stride * 100).toInt()} cm"), style = Type.small)
                            }
                            QuietButton("+", Modifier.width(64.dp)) { store.settings { it.copy(height = (it.height + 1).coerceAtMost(220)) } }
                        }
                    }
                    "health" -> {
                        Text(tr("Часы и браслеты", "Watches and bands"), style = Type.head)
                        Text(tr("Шаги берутся из Health Connect. Если считают и телефон, и часы, за день берётся большее – шаги не удваиваются.",
                            "Steps come from Health Connect. If both the phone and a watch count, the day takes the larger – steps are never doubled."), style = Type.small)
                        Gap(10.dp)
                        // today from each source, and a sync by hand (#19)
                        var syncing by remember { mutableStateOf(false) }
                        val day = w.days[store.today()]
                        Text(tr("Сегодня: телефон – ${day?.phone ?: 0}, Health Connect – ${day?.health ?: 0} шагов. В путь идёт большее.",
                            "Today: phone ${day?.phone ?: 0}, Health Connect ${day?.health ?: 0} steps. The larger one walks."), style = Type.body)
                        if (app.healthToday == -1) Text(tr("Health Connect сейчас не читается: проверьте, что «Книгоходцам» разрешено чтение шагов.",
                            "Health Connect can't be read now: check that Pagewalker may read steps."), style = Type.small.copy(color = Ink.ribbon))
                        else if (app.healthToday == 0) Text(tr("Health Connect за сегодня пуст. Проверьте, что Samsung Health (или приложение часов) передаёт шаги в Health Connect – это включается в его настройках.",
                            "Health Connect has nothing for today. Check that Samsung Health (or your watch app) shares steps with Health Connect – it's in its settings."), style = Type.small.copy(color = Ink.ribbon))
                        Gap(12.dp)
                        MainButton(if (syncing) tr("Обновляю…", "Syncing…") else tr("Обновить шаги сейчас", "Sync steps now"), Modifier.fillMaxWidth()) {
                            if (!syncing) scope.launch {
                                syncing = true
                                runCatching { app.sync() }
                                syncing = false; refresh++
                                Ui.say(when (val n = app.healthToday) {
                                    null, -1 -> tr("Health Connect не ответил.", "Health Connect didn't answer.")
                                    else -> tr("Из Health Connect за сегодня: $n шагов.", "From Health Connect today: $n steps.")
                                })
                            }
                        }
                        Gap(8.dp)
                        QuietButton(tr("Отключить", "Turn off"), Modifier.fillMaxWidth()) { store.settings { it.copy(healthFrom = -1) }; sheet = null }
                    }
                    "backup" -> {
                        Text(tr("Резервная копия", "Backup"), style = Type.head)
                        Text(tr("Шаги, формуляры, свои и скачанные маршруты, черновики – всё в одном файле. Сохраните его перед сменой телефона.",
                            "Steps, formulars, your own and downloaded routes, drafts – all in one file. Save it before you change phones."), style = Type.small)
                        Gap(8.dp)
                        Text(tr("Переходите на версию из Google Play? Сохраните копию, удалите эту версию, поставьте из Google Play и нажмите «Восстановить» – всё вернётся на место.",
                            "Moving to the Google Play version? Save a backup, remove this one, install from Google Play and tap «Restore» – everything comes back."), style = Type.small)
                        Gap(12.dp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            QuietButton(tr("Сохранить", "Save"), Modifier.weight(1f)) { save.launch("pagewalker-${LocalDate.now()}.zip") }
                            QuietButton(tr("Восстановить", "Restore"), Modifier.weight(1f)) { load.launch(arrayOf("application/json", "text/plain", "*/*")) }
                        }
                    }
                    "battery" -> {
                        Text(tr("Шаги теряются?", "Steps getting lost?"), style = Type.head)
                        Text(tr("Некоторые телефоны усыпляют приложения. Разрешите «Книгоходцам» работать в фоне без ограничений батареи и оставьте включённым «Считать в фоне».",
                            "Some phones put apps to sleep. Let Pagewalker run in the background without battery limits, and keep «Count in the background» on."), style = Type.small)
                        Gap(12.dp)
                        MainButton(tr("Открыть настройки телефона", "Open phone settings"), Modifier.fillMaxWidth()) {
                            runCatching { ctx.startActivity(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))) }
                        }
                    }
                    "community" -> {
                        Text(tr("Сообщество и поддержка", "Community and support"), style = Type.head)
                        Gap(6.dp)
                        Line(tr("Сообщить об ошибке", "Report a bug"), "") { go(Community.BUG) }
                        Line(tr("Предложить идею или маршрут", "Suggest an idea or a route"), "") { go(Community.IDEA) }
                        Line(tr("Следить за обновлениями", "Follow updates"), "") { go(Community.FOLLOW) }
                        Line(tr("Чат StillCraft в Telegram", "StillCraft chat on Telegram"), "") { go(Community.CHAT) }
                        Line(tr("Поддержать «Книгоходцев»", "Support Pagewalker"), "") { go(Community.SUPPORT) }
                    }
                    "about" -> {
                        Text(tr("Книгоходцы", "Pagewalker") + " v${BuildConfig.VERSION_NAME}", style = Type.head)
                        Text(tr("Шаги не покидают телефон. Ни рекламы, ни регистрации. В сеть приложение ходит только за новыми маршрутами.",
                            "Steps never leave the phone. No ads, no accounts. The app goes online only for new routes."), style = Type.small)
                        Gap(6.dp)
                        Line(tr("Как сделать свой маршрут-файл", "How to make a route file"), "") { go("https://github.com/bigdevwhale/pagewalker/blob/main/docs/ROUTE_FORMAT.md") }
                        Line(tr("Конфиденциальность", "Privacy"), "") { go("https://github.com/bigdevwhale/pagewalker/blob/main/PRIVACY.md") }
                        Line(tr("Исходный код", "Source code"), "") { go("https://github.com/bigdevwhale/pagewalker") }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickDialog(title: String, options: List<String>, chosen: Int, close: () -> Unit, pick: (Int) -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = close,
        containerColor = Ink.paperDeep,
        title = { Text(title, style = Type.head) },
        text = {
            Column {
                options.forEachIndexed { i, o ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp)).clickable { pick(i); close() }.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(18.dp).border(1.5.dp, if (i == chosen) Ink.ribbon else Ink.inkFaint, CircleShape), contentAlignment = Alignment.Center) {
                            if (i == chosen) Box(Modifier.size(9.dp).background(Ink.ribbon, CircleShape))
                        }
                        Text(o, Modifier.padding(start = 14.dp), style = Type.body)
                    }
                }
            }
        },
        confirmButton = {},
    )
}

/** The StillCraft bot: deep links file a bug or an idea for this app, or follow its releases. */
object Community {
    private const val BOT = "https://t.me/ArcaneWhisperBot?start="
    const val SLUG = "pagewalker"
    const val BUG = "${BOT}bug_$SLUG"
    const val IDEA = "${BOT}wish_$SLUG"
    const val FOLLOW = "${BOT}f_$SLUG"
    const val CHAT = "https://t.me/+Q4gFEDk8O842OGVi"
    const val SUPPORT = "https://bigdevwhale.github.io/stillcraft/support/"
}

/** One setting: its name, and its value (or what to do) on the right. */
@Composable
private fun Line(title: String, value: String, warn: Boolean = false, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(onClick = open).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = Type.body, modifier = Modifier.weight(1f))
        if (value.isNotEmpty()) Text(value, Modifier.padding(start = 8.dp), style = Type.body.copy(fontSize = 15.sp, color = if (warn) Ink.ribbon else Ink.inkSoft))
        Text("  ›", style = Type.body.copy(fontSize = 20.sp, color = Ink.inkFaint))
    }
}

@Composable
private fun Section(title: String) {
    Gap(20.dp)
    Caption(title, color = Ink.ribbon)
    Gap(2.dp)
}

@Composable
private fun Toggle(title: String, on: Boolean, set: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(role = Role.Switch) { set(!on) }
            .semantics { stateDescription = if (on) tr("включено", "on") else tr("выключено", "off") }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f).padding(end = 8.dp), style = Type.body)
        Box(
            Modifier.size(width = 46.dp, height = 26.dp).background(if (on) Ink.ribbon else Ink.paperEdge, RoundedCornerShape(13.dp)).padding(3.dp),
            contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
        ) { Box(Modifier.size(20.dp).background(Ink.paper, CircleShape)) }
    }
}

@Composable
fun Choice(options: List<String>, chosen: Int, pick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().border(1.dp, Ink.paperEdge, RoundedCornerShape(4.dp))) {
        options.forEachIndexed { i, label ->
            val on = i == chosen
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).background(if (on) Ink.ink else Color.Transparent, RoundedCornerShape(3.dp))
                    .semantics { selected = on }.clickable(role = Role.RadioButton) { pick(i) }.padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, style = Type.small.copy(fontSize = 15.sp, color = if (on) Ink.paper else Ink.ink, textAlign = TextAlign.Center)) }
        }
    }
}

