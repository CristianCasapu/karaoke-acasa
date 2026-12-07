package ro.cristiancasapu.karaoke.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** "Mărimea butoanelor" in Settings → Aspect. The touch area never goes below TOUCH (56 dp) at any step. */
enum class UiStep {
    SMALL, MEDIUM, LARGE, XLARGE;

    companion object {
        fun parse(s: String?): UiStep = entries.firstOrNull { it.name == s } ?: SMALL
    }
}

/** How big the buttons look, how far apart things are, and how tall a list row is, for one step. */
data class UiSize(val icon: Dp, val button: Dp, val gap: Dp, val row: Dp, val label: TextUnit, val listTitle: TextUnit) {
    companion object {
        fun of(step: UiStep): UiSize = when (step) {
            UiStep.SMALL -> UiSize(24.dp, 44.dp, 12.dp, 64.dp, 14.sp, 17.sp)
            UiStep.MEDIUM -> UiSize(28.dp, 52.dp, 16.dp, 72.dp, 16.sp, 19.sp)
            UiStep.LARGE -> UiSize(32.dp, 60.dp, 20.dp, 80.dp, 18.sp, 21.sp)
            UiStep.XLARGE -> UiSize(40.dp, 72.dp, 24.dp, 88.dp, 20.sp, 24.sp)
        }
    }
}

val LocalUiSize = staticCompositionLocalOf { UiSize.of(UiStep.SMALL) }
