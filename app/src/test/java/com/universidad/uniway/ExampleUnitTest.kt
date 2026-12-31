package com.universidad.uniway

import org.junit.Test
import org.junit.Assert.*

/**
 * Example local unit test, which will execute on the development machine (host).
 * Simple test to verify JUnit is working correctly.
 */
class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }
    
    @Test
    fun subtraction_isCorrect() {
        assertEquals(2, 4 - 2)
    }
    
    @Test
    fun multiplication_isCorrect() {
        assertEquals(8, 4 * 2)
    }
    
    @Test
    fun division_isCorrect() {
        assertEquals(2, 4 / 2)
    }
}
