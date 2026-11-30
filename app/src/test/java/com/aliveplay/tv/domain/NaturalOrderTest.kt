package com.aliveplay.tv.domain

import com.aliveplay.tv.domain.media.NaturalOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NaturalOrderTest {
    @Test fun numbersCompareByValue() {
        assertEquals(listOf("Ep 2", "Ep 10", "Ep 11"), listOf("Ep 10", "Ep 2", "Ep 11").sortedWith(NaturalOrder))
    }
    @Test fun caseInsensitive() {
        assertTrue(NaturalOrder.compare("apple", "Banana") < 0)
    }
    @Test fun leadingZerosAreEqual() {
        assertEquals(0, NaturalOrder.compare("E01", "E1"))
    }
    @Test fun shorterPrefixFirst() {
        assertTrue(NaturalOrder.compare("Movie", "Movie 2") < 0)
    }
}
