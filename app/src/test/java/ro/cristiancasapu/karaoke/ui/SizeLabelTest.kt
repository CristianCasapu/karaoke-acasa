package ro.cristiancasapu.karaoke.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Emulator 2026-12-07: a small file read "0,0 MB"; under 0,1 MB the size is in KB. */
class SizeLabelTest {
    @Test fun songsAreInMegabytes() = assertEquals("1,5 MB", sizeLabel(1_572_864))
    @Test fun smallFilesAreInKilobytes() = assertEquals("40 KB", sizeLabel(40_960))
}
