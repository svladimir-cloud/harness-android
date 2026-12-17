package ru.harness.dela

import org.junit.Assert.assertEquals
import org.junit.Test

// Сказанное голосом: в пустое поле — с заглавной, к набранному — через пробел.
class VoiceTest {
    @Test fun emptyField() = assertEquals("Купить батарейки завтра", appendSpoken("", " купить батарейки завтра "))
    @Test fun appendsToTyped() = assertEquals("Позвонить маме в субботу вечером", appendSpoken("Позвонить маме ", "в субботу вечером"))
    @Test fun blankFieldWithSpaces() = assertEquals("Идея про кружок", appendSpoken("   ", "идея про кружок"))
}

// Ярлык «Голосом»: значение extra из shortcuts.xml приходит логическим; помощник — ACTION_ASSIST.
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34], application = android.app.Application::class)
class VoiceIntentTest {
    private fun intent(action: String) = android.content.Intent(action)
    @Test fun assist() = assertEquals(true, isVoiceIntent(intent(android.content.Intent.ACTION_ASSIST)))
    @Test fun shortcutBoolean() = assertEquals(true, isVoiceIntent(intent("ru.harness.dela.CAPTURE").putExtra("voice", true)))
    @Test fun shortcutString() = assertEquals(true, isVoiceIntent(intent("ru.harness.dela.CAPTURE").putExtra("voice", "true")))
    @Test fun plainShortcut() = assertEquals(false, isVoiceIntent(intent("ru.harness.dela.CAPTURE")))
    @Test fun nothing() = assertEquals(false, isVoiceIntent(null))
}
