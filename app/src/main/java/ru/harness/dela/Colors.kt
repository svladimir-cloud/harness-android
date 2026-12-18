package ru.harness.dela

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import org.json.JSONObject

// Цвета сфер. Порядок выбора: свой цвет из настроек (хранится на телефоне) →
// цвет по умолчанию (как в Google Календаре владельца) → colorId с сервера
// (colors.json) → серый.
object SphereColors {
    class Swatch(val name: String, val argb: Long)

    // Палитра для выбора в настройках: мягкие тона в духе календаря Google.
    val palette = listOf(
        Swatch("Цветущая вишня", 0xFFE15E7D), Swatch("Фламинго", 0xFFE67C73), Swatch("Томат", 0xFFD9453B),
        Swatch("Мандарин", 0xFFF08A3C), Swatch("Банан", 0xFFF2B92F), Swatch("Цитрон", 0xFFC9B43A),
        Swatch("Авокадо", 0xFF9DB04A), Swatch("Шалфей", 0xFF8FAE8B), Swatch("Базилик", 0xFF3E8E5E),
        Swatch("Эвкалипт", 0xFF2A9D8F), Swatch("Павлин", 0xFF239BD8), Swatch("Черника", 0xFF4A5BB8),
        Swatch("Лаванда", 0xFF7986CB), Swatch("Глициния", 0xFFA98BD6), Swatch("Виноград", 0xFF8E4FA8),
        Swatch("Какао", 0xFF967468), Swatch("Берёза", 0xFFB0A497), Swatch("Графит", 0xFF6F6F6F)
    )
    private fun named(name: String) = palette.first { it.name == name }.argb

    // Как в календаре владельца: Гимназия — «Какао», ФМШ — «Черника», кружки ФМШ —
    // «Глициния», ε — «Цветущая вишня», занятия вуза — «Шалфей».
    private val defaults = mapOf(
        "Учёба" to named("Шалфей"), "ИНТЕЛМЕДТЕХ" to named("Павлин"), "ε" to named("Цветущая вишня"),
        "ФабЛаб" to named("Мандарин"), "Преподавание" to named("Черника"),
        "Преподавание (Гимназия)" to named("Какао"), "Преподавание (ФМШ)" to named("Черника"),
        "Преподавание (кружки ФМШ)" to named("Глициния"), "Преподавание (репетиторство)" to named("Эвкалипт"),
        "Личное" to named("Лаванда"), "Дом" to named("Банан"), "От жены" to named("Фламинго")
    )

    private val google = mapOf(
        "1" to 0xFF7986CB, "2" to 0xFF33B679, "3" to 0xFF8E24AA, "4" to 0xFFE67C73,
        "5" to 0xFFF6BF26, "6" to 0xFFF4511E, "7" to 0xFF039BE5, "8" to 0xFF616161,
        "9" to 0xFF3F51B5, "10" to 0xFF0B8043, "11" to 0xFFD50000
    )
    private const val FALLBACK = 0xFF9E9E9E

    @Volatile var colorIds: Map<String, String> = emptyMap()

    // Своё состояние Compose: экраны перерисуются сразу после выбора в настройках.
    var custom by mutableStateOf<Map<String, Long>>(emptyMap())

    /** Ключ: «Преподавание (ФМШ)» или сфера — как в colors.json. */
    fun key(sphere: String, sub: String?) = if (sub != null) "$sphere ($sub)" else sphere

    private fun byKey(k: String): Long? = custom[k] ?: defaults[k] ?: colorIds[k]?.let { google[it] }

    fun argb(sphere: String, sub: String?): Long =
        (if (sub != null) byKey(key(sphere, sub)) else null) ?: byKey(sphere) ?: FALLBACK

    fun of(sphere: String, sub: String?): Color = Color(argb(sphere, sub))

    fun load(context: Context) {
        val raw = Prefs.plain(context).getString("sphere_colors", null) ?: return
        custom = runCatching {
            val o = JSONObject(raw)
            o.keys().asSequence().associateWith { o.getLong(it) }
        }.getOrDefault(emptyMap())
    }

    /** argb = null — вернуть цвет по умолчанию. */
    fun set(context: Context, key: String, argb: Long?) {
        custom = if (argb == null) custom - key else custom + (key to argb)
        val o = JSONObject()
        custom.forEach { (k, v) -> o.put(k, v) }
        Prefs.plain(context).edit().putString("sphere_colors", o.toString()).apply()
    }
}
