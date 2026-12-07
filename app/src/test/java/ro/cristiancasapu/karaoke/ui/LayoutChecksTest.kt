package ro.cristiancasapu.karaoke.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import androidx.compose.ui.test.junit4.createComposeRule

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-port")
class LayoutChecksTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun a40dpButtonFailsTheTouchCheck() {
        rule.setContent { Box(Modifier.size(40.dp).clickable {}) }
        assertThrows(AssertionError::class.java) { rule.assertAllClickablesAtLeast() }
    }

    @Test
    fun aButtonOverTheAreaFailsAndTheFractionIsMeasured() {
        rule.setContent {
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.size(360.dp, 320.dp).testTag("area"))
                Box(Modifier.size(60.dp).clickable {})
            }
        }
        assertEquals(0.5f, rule.fraction("area"), 0.01f)
        assertThrows(AssertionError::class.java) { rule.assertNoClickableInside("area") }
    }
}
