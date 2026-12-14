package ru.harness.dela

import androidx.compose.ui.graphics.Color

// Цвета событий Google Календаря по colorId (1–11): те же, что у сфер в
// календаре владельца (/workspace/calendar/colors.json).
object SphereColors {
    private val google = mapOf(
        "1" to 0xFF7986CB, "2" to 0xFF33B679, "3" to 0xFF8E24AA, "4" to 0xFFE67C73,
        "5" to 0xFFF6BF26, "6" to 0xFFF4511E, "7" to 0xFF039BE5, "8" to 0xFF616161,
        "9" to 0xFF3F51B5, "10" to 0xFF0B8043, "11" to 0xFFD50000
    )
    private val fallback = 0xFF9E9E9E

    @Volatile var colorIds: Map<String, String> = emptyMap()

    // Ключ в colors.json: «Преподавание (ФМШ)» или сфера.
    fun argb(sphere: String, sub: String?): Long {
        val id = (if (sub != null) colorIds["$sphere ($sub)"] else null) ?: colorIds[sphere]
        return id?.let { google[it] } ?: fallback
    }

    fun of(sphere: String, sub: String?): Color = Color(argb(sphere, sub))
}
