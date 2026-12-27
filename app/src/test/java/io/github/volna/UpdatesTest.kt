package io.github.volna

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatesTest {
    @Test fun comparesVersions() {
        for ((theirs, own) in listOf("1.0.1" to "1.0.0", "0.10.0" to "0.9.1", "2.0" to "1.9.9", "1.0.0.1" to "1.0.0")) assertTrue(theirs, Updates.newer(theirs, own))
        for ((theirs, own) in listOf("1.0.0" to "1.0.0", "1.0" to "1.0.0", "0.9.9" to "0.10.0", "broken" to "0.1.0")) assertFalse(theirs, Updates.newer(theirs, own))
    }
}
