package app.larder.data

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class OpsTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun dir(p: String) = File(tmp.root, p).apply { mkdirs() }
    private fun file(p: String, text: String = p) = File(tmp.root, p).apply { parentFile!!.mkdirs(); writeText(text) }
    private fun fails(block: () -> Unit): String = try { block(); fail("should have failed"); "" } catch (e: java.io.IOException) { Ops.explain(e) }

    @Test fun copyNeverOverwrites() {
        val a = file("a/x.txt", "new"); val b = file("b/x.txt", "old")
        assertEquals("x (1).txt", Ops.copy(a, b.parentFile!!).name)
        assertEquals("old", b.readText())
        assertEquals("x (1).txt", Ops.copy(a, a.parentFile!!).name)
    }

    @Test fun moveNeverOverwrites() {
        val a = file("a/x.txt", "new"); val b = file("b/x.txt", "old")
        val m = Ops.move(a, b.parentFile!!)
        assertEquals("new", m.readText()); assertEquals("old", b.readText()); assertFalse(a.exists())
    }

    @Test fun foldersCopyWhole() {
        file("a/one/two/x.txt"); dir("a/one/empty")
        val c = Ops.copy(File(tmp.root, "a"), dir("b"))
        assertTrue(File(c, "one/two/x.txt").exists()); assertTrue(File(c, "one/empty").isDirectory)
    }

    @Test fun aFolderCannotGoInsideItself() {
        file("a/b/x.txt")
        val a = File(tmp.root, "a")
        assertEquals("A folder can't go inside itself", fails { Ops.move(a, File(a, "b")) })
        assertEquals("A folder can't go inside itself", fails { Ops.copy(a, a) })
        assertTrue(File(a, "b/x.txt").exists())
        dir("ab"); Ops.move(a, File(tmp.root, "ab")) // a name that only starts the same is fine
    }

    @Test fun cancellingACopyLeavesNothingBehind() {
        val a = file("a.bin", "x".repeat(1_000_000)); val b = dir("b")
        assertThrows(IllegalStateException::class.java) { Ops.copy(a, b) { error("cancelled") } }
        assertEquals(0, b.list()!!.size); assertTrue(a.exists())
    }

    @Test fun renameChecks() {
        val a = file("a.txt"); file("b.txt")
        assertEquals("\"b.txt\" already exists here", fails { Ops.rename(a, "b.txt") })
        assertNotNull(Ops.badName("a/b")); assertNotNull(Ops.badName(" ")); assertNotNull(Ops.badName("..")); assertNull(Ops.badName("Été (2).txt"))
        assertEquals("A.txt", Ops.rename(a, "A.txt").name)
    }

    @Test fun deletesThousands() {
        repeat(2500) { file("big/${it % 10}/f$it.txt") }
        Ops.delete(File(tmp.root, "big")); assertFalse(File(tmp.root, "big").exists())
        Ops.delete(File(tmp.root, "big")) // already gone is fine
    }

    @Test fun deletingALinkLeavesWhatItPointsAt() {
        val kept = file("kept/x.txt"); dir("d")
        java.nio.file.Files.createSymbolicLink(File(tmp.root, "d/link").toPath(), kept.parentFile!!.toPath())
        Ops.delete(File(tmp.root, "d")); assertTrue(kept.exists())
    }

    @Test fun zipRoundTrip() {
        file("a/one/x.txt", "hello"); val other = file("b/a", "clash")
        val z = File(tmp.root, "out.zip")
        Ops.zip(listOf(File(tmp.root, "a"), other), z)
        val out = Ops.unzip(z, tmp.root)
        assertEquals("out", out.name); assertEquals("hello", File(out, "a/one/x.txt").readText()); assertEquals("clash", File(out, "a (1)").readText())
        assertEquals("out (1)", Ops.unzip(z, tmp.root).name)
    }

    @Test fun zipCannotEscapeItsFolder() {
        val z = File(tmp.root, "bad.zip")
        ZipOutputStream(z.outputStream()).use { it.putNextEntry(ZipEntry("../../evil.txt")); it.write(1); it.closeEntry() }
        assertTrue("outside" in fails { Ops.unzip(z, dir("in")) }); assertEquals(0, dir("in").list()!!.size)
        assertEquals("The zip is damaged or has a password", fails { Ops.unzip(file("junk.zip"), dir("in")) })
    }

    @Test fun binAndBack() {
        var now = 1_000_000_000_000L
        val bin = Bin({ listOf(tmp.root) }) { now }
        val f = file("docs/x.txt", "keep me")
        bin.put(f); assertFalse(f.exists())
        file("docs/x.txt", "newer"); bin.put(f) // the same name twice
        assertEquals(2, bin.list().size)
        val old = bin.list().first { it.file.readText() == "keep me" }
        assertEquals(f.path, old.binned!!.original)
        dir("docs").deleteRecursively()
        assertEquals("keep me", bin.restore(old).readText()); assertTrue(f.exists())
        val again = bin.restore(bin.list().single())
        assertEquals("x (1).txt", again.name); assertEquals("newer", again.readText())
        assertEquals(0, bin.list().size)
    }

    @Test fun binEmptiesItselfAfterThirtyDays() {
        var now = 1_000_000_000_000L
        val bin = Bin({ listOf(tmp.root) }) { now }
        bin.put(file("old.txt")); now += 20 * 86_400_000L; bin.put(file("new.txt")); now += 11 * 86_400_000L
        bin.purgeOld()
        assertEquals(listOf("new.txt"), bin.list().map { it.name })
    }

    @Test fun binsFifteenHundred() {
        val bin = Bin({ listOf(tmp.root) })
        repeat(1500) { bin.put(file("m/$it.txt")) }
        assertEquals(1500, bin.list().size)
        bin.list().forEach { bin.purge(it) }; assertEquals(0, bin.list().size)
    }

    @Test fun binningAFolderWithAFileCalledFile() { // the bin's own names can't clash with yours
        val bin = Bin({ listOf(tmp.root) }); file("file/info.json", "mine")
        bin.put(File(tmp.root, "file"))
        assertEquals("mine", File(bin.restore(bin.list().single()), "info.json").readText())
    }

    @Test fun duplicates() {
        val big = "x".repeat(50_000)
        val files = listOf(file("a", big), file("b", big), file("c", big.dropLast(1) + "y"), file("d", "tiny"), file("e", "tiny"), file("f", "tin2"), file("g", ""), file("h", ""))
        files[1].setLastModified(1000)
        val found = Dupes.find(files.map(Files::item))
        assertEquals(listOf("b" to 1, "a" to 1), found.take(2).map { it.name to it.set })
        assertEquals(setOf("d", "e"), found.drop(2).map { it.name }.toSet())
        assertEquals(2, Dupes.extras(found).size)
    }
}
