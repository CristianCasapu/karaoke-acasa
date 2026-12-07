package ro.cristiancasapu.karaoke.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Assert.fail

enum class Axis { Vertical, Horizontal }

private val clickable = SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick)

private fun SemanticsNode.label(): String =
    (config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
        ?: config.getOrNull(SemanticsProperties.Text)?.joinToString()
        ?: config.getOrNull(SemanticsProperties.TestTag)
        ?: "node #$id")

/** The owner's rule: everything that can be tapped is at least [min] by [min] (56 dp, TOUCH). */
fun ComposeContentTestRule.assertAllClickablesAtLeast(min: Dp = 56.dp) {
    val px = with(density) { min.toPx() } - 0.5f
    val small = onAllNodes(clickable).fetchSemanticsNodes().filter { n ->
        // A row cut by the edge of a list is still its full size: measure the node, not the visible part.
        val b = n.boundsInRoot
        b.width > 0 && b.height > 0 && (n.size.width < px || n.size.height < px)
    }
    if (small.isNotEmpty()) fail(
        "Ținte sub $min: " + small.joinToString { n ->
            with(density) { "'${n.label()}' ${n.size.width.toDp()}x${n.size.height.toDp()}" }
        },
    )
}

private fun ComposeContentTestRule.rootBounds(): Rect =
    onAllNodes(isRoot()).fetchSemanticsNodes().first().boundsInRoot

/** The share of the window the tagged node takes along [axis]. */
fun ComposeContentTestRule.fraction(tag: String, axis: Axis = Axis.Vertical): Float {
    val b = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    val r = rootBounds()
    return if (axis == Axis.Vertical) b.height / r.height else b.width / r.width
}

/** Nothing tappable lies over the tagged area, except what belongs to it. */
fun ComposeContentTestRule.assertNoClickableInside(tag: String) {
    val area = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
    fun inside(n: SemanticsNode): Boolean {
        var p: SemanticsNode? = n
        while (p != null) { if (p.id == area.id) return true; p = p.parent }
        return false
    }
    val over = onAllNodes(clickable, useUnmergedTree = true).fetchSemanticsNodes().filter { n ->
        !inside(n) && n.boundsInRoot.intersect(area.boundsInRoot).let { it.width > 1f && it.height > 1f }
    }
    assertTrue("Peste zona '$tag': " + over.joinToString { it.label() }, over.isEmpty())
}
