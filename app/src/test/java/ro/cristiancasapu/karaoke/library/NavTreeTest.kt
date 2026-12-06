package ro.cristiancasapu.karaoke.library

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class NavTreeTest {
    private fun f(p: String, n: Int) = Entry.Folder(File(p), n, 0, 0)
    private val kids = mapOf(
        File("/s/Music") to listOf(f("/s/Music/Pop", 3), f("/s/Music/Populara", 2)),
        File("/s/Music/Pop") to listOf(f("/s/Music/Pop/Live", 1)),
    )
    private val top = listOf(f("/s/Music", 6), f("/s/Download", 1))
    private fun visible(expanded: Set<File>) =
        NavTree.visible(top, expanded) { kids[it].orEmpty() }.map { "  ".repeat(it.depth) + it.label + (if (it.expandable) (if (it.expanded) " -" else " +") else "") }

    @Test
    fun collapsedShowsOnlyTheMusicFolders() {
        assertEquals(listOf("Music +", "Download"), visible(emptySet()))
    }

    @Test
    fun expandingShowsChildrenIndentedInOrder() {
        assertEquals(
            listOf("Music -", "  Pop -", "    Live", "  Populara", "Download"),
            visible(setOf(File("/s/Music"), File("/s/Music/Pop"))),
        )
    }

    @Test
    fun aChildOfACollapsedFolderStaysHidden() {
        assertEquals(listOf("Music +", "Download"), visible(setOf(File("/s/Music/Pop"))))
    }

    @Test
    fun openingAFolderExpandsItsAncestors() {
        val roots = listOf(File("/s/Music"), File("/s/Download"))
        assertEquals(setOf(File("/s/Music"), File("/s/Music/Pop")), NavTree.pathTo(File("/s/Music/Pop/Live"), roots))
        assertEquals(emptySet<File>(), NavTree.pathTo(File("/s/Music"), roots))
    }

    @Test
    fun breadcrumbStartsAtTheMusicFolder() {
        val roots = listOf(File("/s/Music"))
        assertEquals(listOf("Music", "Pop", "Live"), NavTree.crumbs(File("/s/Music/Pop/Live"), roots).map { it.name })
    }
}
