package com.github.adibfara.verse.core.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SemanticVersionTest {

    @Test
    fun parsesStandardAndPrefixedVersions() {
        assertEquals(SemanticVersion(1, 2, 3), SemanticVersion.parse("1.2.3"))
        assertEquals(SemanticVersion(1, 2, 3), SemanticVersion.parse("v1.2.3"))
        assertEquals(SemanticVersion(1, 2, 3), SemanticVersion.parse(" V1.2.3 "))
        assertEquals(SemanticVersion(1, 2, 0), SemanticVersion.parse("1.2"))
        assertEquals(SemanticVersion(2, 0, 0), SemanticVersion.parse("v2"))
        assertEquals(SemanticVersion(1, 2, 3, "beta.1"), SemanticVersion.parse("v1.2.3-beta.1"))
        assertEquals(SemanticVersion(1, 2, 3, "rc.2"), SemanticVersion.parse("1.2.3-rc.2+build.45"))
        assertEquals(SemanticVersion(1, 2, 3), SemanticVersion.parse("1.2.3+20270101"))
    }

    @Test
    fun rejectsInvalidVersions() {
        assertNull(SemanticVersion.parse(""))
        assertNull(SemanticVersion.parse("   "))
        assertNull(SemanticVersion.parse("v"))
        assertNull(SemanticVersion.parse("1.2.3.4"))
        assertNull(SemanticVersion.parse("1.a.3"))
        assertNull(SemanticVersion.parse("1.-2.3"))
        assertNull(SemanticVersion.parse("1.2.3-"))
        assertNull(SemanticVersion.parse("release-1"))
    }

    @Test
    fun ordersVersionsAccordingToSemVer() {
        val v100Alpha = SemanticVersion.parse("1.0.0-alpha")!!
        val v100Alpha1 = SemanticVersion.parse("1.0.0-alpha.1")!!
        val v100Alpha2 = SemanticVersion.parse("1.0.0-alpha.2")!!
        val v100Alpha10 = SemanticVersion.parse("1.0.0-alpha.10")!!
        val v100Beta = SemanticVersion.parse("1.0.0-beta")!!
        val v100 = SemanticVersion.parse("1.0.0")!!
        val v101 = SemanticVersion.parse("1.0.1")!!
        val v110 = SemanticVersion.parse("1.1.0")!!
        val v200 = SemanticVersion.parse("2.0.0")!!

        val ordered = listOf(
            v100Alpha,
            v100Alpha1,
            v100Alpha2,
            v100Alpha10,
            v100Beta,
            v100,
            v101,
            v110,
            v200,
        )
        for (index in 0 until ordered.lastIndex) {
            assertTrue(ordered[index] < ordered[index + 1], "${ordered[index]} should be < ${ordered[index + 1]}")
        }
        assertEquals("1.2.3-beta.1", SemanticVersion(1, 2, 3, "beta.1").toString())
        assertEquals("1.2.3", SemanticVersion(1, 2, 3).toString())
    }
}
