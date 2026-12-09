package ro.cristiancasapu.karaoke.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ro.cristiancasapu.karaoke.R

/** Spec 5.5: the widest a screen's text and fields get, so lines stay readable on a tablet. */
val SCREEN_MAX_WIDTH = 640.dp

/**
 * The frame of every screen except the library and the player (spec 5.5): a top row with back and the title,
 * margins of 16 dp (24 dp from 600 dp wide), 24 dp between sections, at most [SCREEN_MAX_WIDTH] wide and centred,
 * and the screen's main actions in [bottom], docked under the content so they never scroll away.
 * [scroll] false: the content scrolls itself (a list, the editor's lines) and gets the remaining height.
 */
@Composable
fun ScreenColumn(
    title: String?,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    bottom: (@Composable RowScope.() -> Unit)? = null,
    scroll: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    /** Settings on a tablet hold their list of themes beside the content, so they are wider (2026-12-09). */
    contentMaxWidth: Dp = SCREEN_MAX_WIDTH,
    contentTag: String = "screen-content",
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            val pad = if (maxWidth >= 600.dp) 24.dp else 16.dp
            Column(Modifier.fillMaxSize()) {
                if (title != null || onBack != null) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = TOUCH).padding(horizontal = pad - 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        onBack?.let { TouchIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.up), it) }
                        Text(
                            title.orEmpty(), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(start = 8.dp),
                        )
                        actions()
                    }
                }
                Box(
                    Modifier.weight(1f).fillMaxWidth().then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        Modifier.widthIn(max = contentMaxWidth).fillMaxWidth().then(if (scroll) Modifier else Modifier.fillMaxSize())
                            .padding(horizontal = pad, vertical = 8.dp).testTag(contentTag),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        content = content,
                    )
                }
                bottom?.let { b ->
                    Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Row(
                                Modifier.widthIn(max = SCREEN_MAX_WIDTH).fillMaxWidth().padding(horizontal = pad, vertical = 8.dp).testTag("screen-bottom"),
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                                verticalAlignment = Alignment.CenterVertically,
                                content = b,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** A section heading inside a [ScreenColumn] (spec 5.5: titleMedium). */
@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}
