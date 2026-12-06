package app.pagewalker.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pagewalker.app
import app.pagewalker.work.Notes
import app.pagewalker.domain.Lang
import app.pagewalker.domain.tr
import app.pagewalker.ui.kit.BookCover
import app.pagewalker.ui.kit.Gap
import app.pagewalker.ui.kit.Ink
import app.pagewalker.ui.kit.MainButton
import app.pagewalker.ui.kit.QuietButton
import app.pagewalker.ui.kit.TextAction
import app.pagewalker.ui.kit.Type
import kotlinx.coroutines.launch

/** Three short pages: what this is, the walker's height for the stride, and counting steps. */
@Composable
fun Welcome() {
    val ctx = LocalContext.current
    val app = ctx.app
    val store = app.store
    val routes by app.library.routes.collectAsState()
    var page by remember { mutableIntStateOf(0) }
    var height by remember { mutableIntStateOf(store.now().settings.height) }
    var miles by remember { mutableStateOf(store.now().settings.miles) }
    var asked by remember { mutableIntStateOf(0) }
    val motion = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { asked++ }
    val notes = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { asked++ }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            repeat(3) { i -> Box(Modifier.padding(4.dp).size(8.dp).background(if (i == page) Ink.ribbon else Ink.paperEdge, CircleShape)) }
        }
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center) {
            when (page) {
                0 -> {
                    val covers = listOfNotNull(routes["redcap"], routes["dover"], routes["whw"])
                    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                        covers.forEachIndexed { i, r ->
                            BookCover(r, Modifier.offset(x = ((i - 1) * 82).dp, y = (if (i == 1) -8 else 6).dp).rotate((i - 1) * 7f).size(110.dp, 158.dp).shadow(4.dp))
                        }
                    }
                    Gap(28.dp)
                    Text(tr("Книгоходцы", "Pagewalker"), style = Type.title.copy(fontSize = 38.sp, lineHeight = 40.sp))
                    Gap(10.dp)
                    Text(tr("Ваши обычные шаги ведут по дорогам из книг и по настоящим тропам. Выберите маршрут на полке и гуляйте как всегда – этапы с картинками и цитатами откроются сами.",
                        "Your everyday steps walk the roads of books and real trails. Pick a route on the shelf and walk as you always do – stages with pictures and quotes open by themselves."), style = Type.body)
                    Gap(8.dp)
                    Text(tr("Есть короткие прогулки на вечер и долгие походы на месяцы. Пройденные маршруты встают на полку.",
                        "There are short evening strolls and long journeys for months. Walked routes go on your shelf."), style = Type.small)
                }
                1 -> {
                    Text(tr("Какой у вас рост?", "How tall are you?"), style = Type.title)
                    Gap(8.dp)
                    Text(tr("По росту считаем длину шага, а по шагам – километры.", "Your height gives the stride, and the stride turns steps into distance."), style = Type.body)
                    Gap(24.dp)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        QuietButton("−", Modifier.size(56.dp)) { height = (height - 1).coerceAtLeast(100) }
                        Text("$height " + tr("см", "cm"), Modifier.padding(horizontal = 24.dp), style = Type.title.copy(fontSize = 40.sp))
                        QuietButton("+", Modifier.size(56.dp)) { height = (height + 1).coerceAtMost(220) }
                    }
                    Gap(10.dp)
                    Text(tr("Шаг ≈ ${(0.415 * height).toInt()} см", "Stride ≈ ${(0.415 * height).toInt()} cm"), Modifier.fillMaxWidth(), style = Type.small.copy(textAlign = TextAlign.Center))
                    Gap(24.dp)
                    Text(tr("Расстояния", "Distances"), style = Type.body)
                    Gap(6.dp)
                    Choice(listOf(tr("Километры", "Kilometres"), tr("Мили", "Miles")), if (miles) 1 else 0) { miles = it == 1 }
                }
                else -> {
                    Text(tr("Шаги считает телефон", "Your phone counts the steps"), style = Type.title)
                    Gap(8.dp)
                    Text(tr("Приложению нужно разрешение на счёт шагов. Шаги никуда не отправляются.",
                        "The app needs permission to count steps. They never leave the phone."), style = Type.body)
                    Gap(16.dp)
                    val sensor = app.sensor.allowed.also { asked }
                    if (Build.VERSION.SDK_INT >= 29) {
                        if (sensor) Text("✓ " + tr("Счёт шагов разрешён", "Step counting allowed"), style = Type.body.copy(color = Ink.sage))
                        else QuietButton(tr("Разрешить счёт шагов", "Allow step counting"), Modifier.fillMaxWidth()) { motion.launch(Manifest.permission.ACTIVITY_RECOGNITION) }
                    }
                    if (Build.VERSION.SDK_INT >= 33) {
                        Gap(10.dp)
                        // re-read after the system dialog, like the step permission above (#8)
                        if (Notes.allowed(ctx).also { asked }) Text("✓ " + tr("Сообщения об этапах разрешены", "Stage notifications allowed"), style = Type.body.copy(color = Ink.sage))
                        else QuietButton(tr("Сообщать о новых этапах", "Tell me about new stages"), Modifier.fillMaxWidth()) { notes.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    }
                    Gap(14.dp)
                    Text(tr("Часы и браслеты можно подключить потом: Билет → Настройки → Health Connect.",
                        "Watches and bands can be connected later: Ticket → Settings → Health Connect."), style = Type.small)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (page > 0) TextAction(tr("Назад", "Back"), color = Ink.inkSoft) { page-- }
            Box(Modifier.weight(1f))
            MainButton(if (page < 2) tr("Дальше", "Next") else tr("Начать", "Start"), Modifier.size(width = 170.dp, height = 52.dp)) {
                if (page < 2) page++
                else {
                    store.begin(height, miles)
                    Lang.miles = miles
                    Ui.welcome = false
                    Ui.tab = Tab.PATH
                    app.scope.launch { runCatching { app.sync() } }
                }
            }
        }
    }
}
