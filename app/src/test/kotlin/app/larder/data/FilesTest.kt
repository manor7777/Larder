package app.larder.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FilesTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun sizes() {
        assertEquals("999 B", Files.size(999))
        assertEquals("1 KB", Files.size(1000))
        assertEquals("1 MB", Files.size(999_900).replace(".0", ""))
        assertEquals("2.5 MB", Files.size(2_500_000))
        assertEquals("197 GB", Files.size(197_000_000_000))
        assertEquals("1.0 TB", Files.size(1_000_000_000_000))
    }

    @Test fun ages() {
        val now = 100_000_000L
        fun ago(s: Long) = Files.ago(now - s, now)
        assertEquals("Just now", ago(-50)) // a clock that disagrees isn't the future
        assertEquals("Just now", ago(59))
        assertEquals("5 min ago", ago(300))
        assertEquals("1 hour ago", ago(3600))
        assertEquals("2 days ago", ago(2 * 86_400))
        assertEquals("1 week ago", ago(8 * 86_400))
        assertEquals("1 month ago", ago(31 * 86_400))
    }

    @Test fun foldersComeFirstAndHiddenFilesDont() {
        tmp.newFile("b.txt"); tmp.newFile("A.txt"); tmp.newFile(".hidden"); tmp.newFolder("zed")
        assertEquals(listOf("zed", "A.txt", "b.txt"), Sort(SortBy.Name, false).apply(Files.list(tmp.root)!!).map { it.name })
    }

    @Test fun unreadableFolderIsNotAnEmptyOne() = assertNull(Files.list(File(tmp.root, "missing")))

    @Test fun kinds() {
        fun kind(n: String) = Item("/x/$n", n, 1, 1).kind
        assertEquals(Kind.Image, kind("Photo.JPG"))
        assertEquals(Kind.Apk, kind("app.apk"))
        assertEquals(Kind.Other, kind("README"))
    }

    @Test fun sorting() {
        val items = listOf(Item("/b", "b", 5, 1), Item("/a", "a", 9, 3), Item("/d", "d", 0, 2, isDir = true))
        fun order(by: SortBy, down: Boolean) = Sort(by, down).apply(items).joinToString("") { it.name }
        assertEquals("dab", order(SortBy.Name, false))
        assertEquals("dba", order(SortBy.Name, true))
        assertEquals("dab", order(SortBy.Date, true))
        assertEquals("dba", order(SortBy.Size, false))
    }
}
