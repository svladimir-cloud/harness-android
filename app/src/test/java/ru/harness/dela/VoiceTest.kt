package ru.harness.dela

import org.junit.Assert.assertEquals
import org.junit.Test

// Сказанное голосом: в пустое поле — с заглавной, к набранному — через пробел.
class VoiceTest {
    @Test fun emptyField() = assertEquals("Купить батарейки завтра", appendSpoken("", " купить батарейки завтра "))
    @Test fun appendsToTyped() = assertEquals("Позвонить маме в субботу вечером", appendSpoken("Позвонить маме ", "в субботу вечером"))
    @Test fun blankFieldWithSpaces() = assertEquals("Идея про кружок", appendSpoken("   ", "идея про кружок"))
}
