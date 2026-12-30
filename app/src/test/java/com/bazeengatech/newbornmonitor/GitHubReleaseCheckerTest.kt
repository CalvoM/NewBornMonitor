package com.bazeengatech.newbornmonitor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GitHubReleaseCheckerTest {
    @Test
    fun stableReleaseTagMapsToMonotonicAndroidVersionCode() {
        assertEquals(1_000_000, "v1.0.0".toAndroidVersionCode())
        assertEquals(1_002_003, "v1.2.3".toAndroidVersionCode())
        assertEquals(2_000_000, "v2.0.0".toAndroidVersionCode())
    }

    @Test
    fun invalidOrUnrepresentableReleaseTagsAreIgnored() {
        assertNull("1.2.3".toAndroidVersionCode())
        assertNull("v1.2".toAndroidVersionCode())
        assertNull("v1.1000.0".toAndroidVersionCode())
        assertNull("v2148.0.0".toAndroidVersionCode())
    }
}
