package ro.cristiancasapu.karaoke.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import ro.cristiancasapu.karaoke.ui.TouchIconButton

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class UiSizeTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun stepsMatchTheSpecTable() {
        assertEquals(UiSize(24.dp, 44.dp, 12.dp, 64.dp, 14.sp, 17.sp), UiSize.of(UiStep.SMALL))
        assertEquals(UiSize(28.dp, 52.dp, 16.dp, 72.dp, 16.sp, 19.sp), UiSize.of(UiStep.MEDIUM))
        assertEquals(UiSize(32.dp, 60.dp, 20.dp, 80.dp, 18.sp, 21.sp), UiSize.of(UiStep.LARGE))
        assertEquals(UiSize(40.dp, 72.dp, 24.dp, 88.dp, 20.sp, 24.sp), UiSize.of(UiStep.XLARGE))
    }

    @Test
    fun touchIsNeverBelow56() {
        rule.setContent {
            CompositionLocalProvider(LocalUiSize provides UiSize.of(UiStep.SMALL)) {
                TouchIconButton(Icons.Filled.Search, "Caută", {})
            }
        }
        val b = rule.onNodeWithContentDescription("Caută", useUnmergedTree = false).getBoundsInRoot()
        assertTrue("${b.width} x ${b.height}", b.width >= 56.dp && b.height >= 56.dp)
    }
}
