package app.pagewalker

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import app.pagewalker.data.Backup
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

/** A backup takes your own routes and drafts along, not only walker.json (#17). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BackupTest {
    @Test fun routesAndDraftsGoAlong() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        File(ctx.filesDir, "routes/mine/img").mkdirs()
        File(ctx.filesDir, "routes/mine/route.json").writeText("{}")
        File(ctx.filesDir, "routes/mine/img/1.jpg").writeBytes(byteArrayOf(1, 2, 3))
        File(ctx.filesDir, "drafts").mkdirs()
        File(ctx.filesDir, "drafts/d1.json").writeText("""{"cover":"file:///data/user/0/other/files/drafts/d1/a.jpg"}""")
        val out = ByteArrayOutputStream()
        Backup.write(ctx, """{"start":5}""", out)
        File(ctx.filesDir, "routes").deleteRecursively(); File(ctx.filesDir, "drafts").deleteRecursively()
        val u = Backup.read(ctx, out.toByteArray().inputStream())!!
        assertEquals("""{"start":5}""", u.world)
        Backup.moveIn(ctx, u)
        assertEquals(3, File(ctx.filesDir, "routes/mine/img/1.jpg").length())
        val here = File(ctx.filesDir, "drafts").absolutePath
        assertEquals("""{"cover":"file://$here/d1/a.jpg"}""", File(ctx.filesDir, "drafts/d1.json").readText())
        // an old plain-JSON backup still reads
        assertEquals("""{"start":1}""", Backup.read(ctx, """{"start":1}""".byteInputStream())!!.world)
    }
}
