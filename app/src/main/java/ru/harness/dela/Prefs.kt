package ru.harness.dela

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

// Адрес сервера и токен — в зашифрованном хранилище; кэш «Сейчас» для
// виджета и работы без сети — в обычном (там нет секретов).
object Prefs {
    private const val SECURE = "dela_secure"
    private const val PLAIN = "dela_plain"

    private fun secure(context: Context): SharedPreferences {
        val key = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        return EncryptedSharedPreferences.create(
            context, SECURE, key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun plain(context: Context): SharedPreferences = context.getSharedPreferences(PLAIN, Context.MODE_PRIVATE)

    fun serverUrl(context: Context): String = secure(context).getString("url", "") ?: ""
    fun token(context: Context): String = secure(context).getString("token", "") ?: ""
    fun configured(context: Context): Boolean = serverUrl(context).isNotBlank() && token(context).isNotBlank()

    fun save(context: Context, url: String, token: String) {
        secure(context).edit().putString("url", url.trim().trimEnd('/')).putString("token", token.trim()).apply()
    }

    fun certPassword(context: Context): String = secure(context).getString("cert_pass", "") ?: ""
    fun saveCertPassword(context: Context, password: String) {
        secure(context).edit().putString("cert_pass", password).apply()
    }

    fun cachedNow(context: Context): String? = plain(context).getString("now", null)
    fun cacheNow(context: Context, json: String) {
        plain(context).edit().putString("now", json).putLong("now_at", System.currentTimeMillis()).apply()
    }
    fun cachedAt(context: Context): Long = plain(context).getLong("now_at", 0L)

    // Последние выбранные сферы — первыми в окне записи и в выборе сферы дела.
    fun recentSpheres(context: Context): List<String> =
        (plain(context).getString("recent_spheres", "") ?: "").split('\n').filter { it.isNotBlank() }

    fun rememberSphere(context: Context, sphere: String) {
        val list = (listOf(sphere) + recentSpheres(context).filter { it != sphere }).take(5)
        plain(context).edit().putString("recent_spheres", list.joinToString("\n")).apply()
    }

    // Постоянный идентификатор устройства для статистики (не связан с аккаунтом).
    fun deviceId(context: Context): String {
        val p = plain(context)
        return p.getString("device", null) ?: ("a" + java.util.UUID.randomUUID().toString().take(8)).also {
            p.edit().putString("device", it).apply()
        }
    }
}
