package musix.android

import musix.android.update.Versions
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionsTest {
    @Test fun newerMinor() = assertTrue(Versions.isNewer("v0.3.0", "0.2.0"))
    @Test fun newerPatchAndLength() = assertTrue(Versions.isNewer("0.2.1", "0.2"))
    @Test fun tenIsGreaterThanNine() = assertTrue(Versions.isNewer("0.10.0", "0.9.0"))
    @Test fun equalIsNotNewer() = assertFalse(Versions.isNewer("v0.2.0", "0.2.0"))
    @Test fun olderIsNotNewer() = assertFalse(Versions.isNewer("0.1.9", "0.2.0"))
}
