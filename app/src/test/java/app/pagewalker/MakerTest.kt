package app.pagewalker

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import app.pagewalker.data.Drafts
import app.pagewalker.data.Library
import app.pagewalker.domain.Engine
import app.pagewalker.domain.Kind
import app.pagewalker.domain.Lang
import app.pagewalker.domain.Origin
import app.pagewalker.domain.Place
import app.pagewalker.domain.Pt
import app.pagewalker.domain.Route
import app.pagewalker.domain.RouteMap
import app.pagewalker.domain.Stage
import app.pagewalker.domain.Txt
import app.pagewalker.ui.MapPlacer
import app.pagewalker.ui.QueueSheet
import app.pagewalker.ui.fileName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The app without its background work. */
class QuietApp : App() {
    override fun background() {}
}

/** Making a route: the map under the finger, the saved file, and the queue put in order by hand. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = QuietApp::class, qualifiers = "w400dp-h860dp-xhdpi")
class MakerTest {
    @get:Rule val rule = createComposeRule()
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    private fun picture(name: String, w: Int, h: Int): Uri {
        val f = File(ctx.cacheDir, name)
        f.outputStream().use { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 80, it) }
        return Uri.fromFile(f)
    }

    /** #24: taps put the stages one after another; a drag moves the lantern under the finger and nothing else. */
    @Test fun tapsPlaceAndDragsMove() {
        val at = mutableStateListOf<Pt?>(null, null, null)
        rule.setContent {
            MapPlacer(ImageBitmap(400, 300), listOf("a", "b", "c"), at.mapIndexed { i, p -> Place(i.toDouble(), p) }, { i, p -> at[i] = p }, {}, {})
        }
        fun tap(x: Float, y: Float) { rule.onNodeWithTag("placer").performTouchInput { down(Offset(width * x, height * y)); up() }; rule.waitForIdle() }
        tap(.1f, .9f); tap(.5f, .5f); tap(.9f, .2f)
        assertEquals(.1f, at[0]!!.first, .01f); assertEquals(.5f, at[1]!!.second, .01f); assertEquals(.9f, at[2]!!.first, .01f)
        rule.onNodeWithTag("placer").performTouchInput { down(Offset(width * .5f, height * .5f - 10f)); repeat(10) { moveBy(Offset(width * .02f, 0f)) }; up() }
        rule.waitForIdle()
        assertEquals(.7f, at[1]!!.first, .02f)
        assertEquals(.1f, at[0]!!.first, .01f); assertEquals(.9f, at[2]!!.first, .01f)
    }

    /** #22: the handle takes a row down past the next ones. */
    @Test fun theQueueIsDraggedIntoOrder() {
        Lang.ru = false
        val store = ctx.app.store
        store.world.value.queue.forEach { store.dequeue(it.route) }
        val ids = listOf("redcap", "dover", "whw")
        ids.forEach { store.enqueue(it, 1) }
        val routes = ids.associateWith { Route(it, Kind.NOVEL, Txt.of(it), Txt.EMPTY, listOf(Stage(0.0, Txt.of("a")), Stage(9.0, Txt.of("b")))) }
        rule.setContent {
            val w by store.world.collectAsState()
            QueueSheet(w, routes, Engine.snapshot(w, routes))
        }
        rule.onNodeWithContentDescription("Drag “redcap”").performTouchInput { down(center); repeat(20) { moveBy(Offset(0f, height * .17f)) }; up() }
        rule.waitForIdle()
        assertEquals(listOf("dover", "whw", "redcap"), store.world.value.queue.map { it.route })
        store.queueOrder(listOf("redcap"))
        assertEquals(listOf("redcap", "dover", "whw"), store.world.value.queue.map { it.route })
    }

    /** #24, #23: the map is kept with the route, goes into the file, and comes back out of it. */
    @Test fun theMapTravelsInTheFile() {
        val lib = ctx.app.library
        val r = Route("my-map", Kind.HOMEMADE, Txt.of("М"), Txt.EMPTY,
            listOf(Stage(0.0, Txt.of("a"), cite = Txt.of("гл. 1"), pt = 0), Stage(20.0, Txt.of("b"), day = 2.0, pt = 1)),
            map = RouteMap(null, listOf(.1f to .2f, .8f to .9f)), shorter = listOf(10), origin = Origin.USER)
        val saved = (lib.saveOwn(r, emptyMap(), picture("c.jpg", 60, 90), picture("m.jpg", 300, 200)) as Library.Result.Ok).route
        assertTrue(lib.open(saved, saved.map!!.image!!) != null)
        val file = lib.export(saved)
        lib.delete("my-map")
        val back = (lib.install(file.inputStream(), Origin.USER) as Library.Result.Ok).route
        assertTrue(lib.open(back, back.map!!.image!!)!!.use { it.readBytes() }.isNotEmpty())
        assertEquals(listOf(0, 1), back.stages.map { it.pt }); assertEquals(listOf(1, 10), back.editions)
        assertEquals("гл. 1", back.stages[0].cite.text); assertEquals(2.0, back.stages[1].day!!, 0.0)
        // saved again without a new picture, the map stays; taken away, its file goes too
        val again = (lib.saveOwn(back, emptyMap(), null) as Library.Result.Ok).route
        assertTrue(lib.open(again, again.map!!.image!!) != null)
        val without = (lib.saveOwn(again.copy(map = null), emptyMap(), null) as Library.Result.Ok).route
        assertTrue(File(without.dir).listFiles()!!.none { it.name.startsWith("map") })
        lib.delete("my-map")
    }

    /** #25, #27: a route made in the app says «Заметка» on any shelf; a name of one's own goes into the file and back. */
    @Test fun notesAreCalledAsTheMakerLikes() {
        Lang.ru = true
        val stages = listOf(Stage(0.0, Txt.of("a"), note = Txt.of("n")), Stage(9.0, Txt.of("b")))
        val mine = Route("my-notes", Kind.NOVEL, Txt.of("М"), Txt.EMPTY, stages, origin = Origin.USER)
        assertEquals("Заметка", mine.noteLabel)
        assertEquals("На самом деле", mine.copy(id = "book").noteLabel)
        assertEquals("Заметка", mine.copy(id = "book", kind = Kind.GAME).noteLabel)
        val film = Route.noteTitle(" в фильме", Txt.EMPTY)
        assertEquals("In the film", film.en)
        assertEquals("Что сейчас", Route.noteTitle("Что сейчас", Txt.EMPTY).text)
        assertEquals("", Route.noteTitle("", film).text)
        val lib = ctx.app.library
        val saved = (lib.saveOwn(mine.copy(noteTitle = film), emptyMap(), null) as Library.Result.Ok).route
        val file = lib.export(saved)
        lib.delete("my-notes")
        val back = (lib.install(file.inputStream(), Origin.USER) as Library.Result.Ok).route
        assertEquals("В фильме", back.noteLabel)
        lib.delete("my-notes")
    }

    /** #26: the same map in another size keeps its marks; another shape doesn't. */
    @Test fun aBiggerCopyOfTheMapHasTheSameShape() {
        fun bmp(w: Int, h: Int) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        assertTrue(app.pagewalker.data.Pictures.sameShape(bmp(1000, 1777), bmp(2000, 3555)))
        assertTrue(!app.pagewalker.data.Pictures.sameShape(bmp(1000, 1777), bmp(2000, 2000)))
        assertTrue(!app.pagewalker.data.Pictures.sameShape(null, bmp(2, 2)))
    }

    /** #26: a map with nothing marked on it isn't put on the shelf without a word. */
    @Test fun anUnmarkedMapAsksFirst() {
        Lang.ru = false
        ctx.app.drafts.save(Drafts.Doc("my-bare", title = "Bare", map = picture("big.jpg", 2000, 1500).toString(),
            stages = listOf(Drafts.Stage("0", "a"), Drafts.Stage("9", "b"))))
        rule.setContent { app.pagewalker.ui.Editor("my-bare") }
        fun put() { rule.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToNode(hasText("Put on the shelf")); rule.onNodeWithText("Put on the shelf").performClick(); rule.waitForIdle() }
        put()
        rule.onNodeWithText("No stages on the map").assertExists()
        assertEquals(null, ctx.app.library["my-bare"])
        rule.onNodeWithText("Leave it so").performClick(); rule.waitForIdle()
        assertTrue(ctx.app.library["my-bare"]!!.map!!.image != null)
        ctx.app.library.delete("my-bare")
    }

    /** #28: the whole passage goes into the message when it isn't on the card. */
    @Test fun thePassageGoesIntoTheMessage() {
        Lang.ru = true
        val long = "слово ".repeat(200).trim()
        val r = Route("x", Kind.NOVEL, Txt.of("Книга"), Txt.EMPTY, listOf(Stage(0.0, Txt.of("Дом"), text = Txt.of(long), cite = Txt.of("гл. 1")), Stage(9.0, Txt.of("b"))))
        assertEquals(long + "\n– гл. 1", app.pagewalker.share.Postcard.passage(r, 0))
        assertEquals("", app.pagewalker.share.Postcard.passage(r, 1))
    }

    /** Drafts of the older versions still open. */
    @Test fun anOldDraftReads() {
        File(ctx.filesDir, "drafts").mkdirs()
        File(ctx.filesDir, "drafts/old.json").writeText("""{"id":"old","title":"T","stages":[{"km":"0","title":"a"}]}""")
        val d = Drafts(ctx)["old"]!!
        assertEquals(null, d.shorter); assertEquals(null, d.stages[0].x)
    }

    @Test fun fileNamesAreSafe() {
        assertEquals("Дом 1 2", fileName(" Дом: 1/2?. "))
        assertEquals("route", fileName("///"))
    }
}
