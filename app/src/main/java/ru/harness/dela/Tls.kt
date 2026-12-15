package ru.harness.dela

import android.content.Context
import java.io.ByteArrayInputStream
import java.io.File
import java.net.InetAddress
import java.net.Socket
import java.security.KeyStore
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory

// Вход к серверу по mTLS без домена (сервер: infra/tasks-api/tls в harness-app).
// Сервер — по IP на 443, где stunnel отличает приложение от SSH по имени «dela»
// в TLS (SNI). Телефон предъявляет свой сертификат из phone.p12 и доверяет
// только своему CA из того же файла — системные CA здесь не используются.
object Tls {
    // Имя в сертификате сервера (проверяем его сами).
    const val SERVER_NAME = "dela"
    // Имя в TLS (SNI), по которому stunnel выбирает приложение. С точкой:
    // Android (Conscrypt) не отправляет SNI без точки в имени — «dela» молча
    // пропадало, и stunnel отвечал сертификатом SSH (2026-12-15).
    const val SNI_NAME = "dela.harness"
    private const val FILE = "dela.p12"

    @Volatile private var cached: SSLSocketFactory? = null

    private fun file(context: Context) = File(context.filesDir, FILE)

    fun hasCert(context: Context): Boolean = file(context).exists()

    // Проверить и сохранить файл сертификата; null — всё хорошо, иначе текст ошибки.
    fun import(context: Context, bytes: ByteArray, password: String): String? {
        val err = runCatching { build(bytes, password) }.exceptionOrNull()
        if (err != null) return when {
            err.message?.contains("password", ignoreCase = true) == true || err.cause?.message?.contains("password", ignoreCase = true) == true -> "Неверный пароль сертификата"
            else -> "Не похоже на сертификат телефона (phone.p12): ${err.message}"
        }
        file(context).writeBytes(bytes)
        Prefs.saveCertPassword(context, password)
        cached = null
        return null
    }

    fun forget(context: Context) {
        file(context).delete()
        Prefs.saveCertPassword(context, "")
        cached = null
    }

    // Имя владельца сертификата («phone») — показать в настройках.
    fun subject(context: Context): String? = runCatching {
        val ks = KeyStore.getInstance("PKCS12").apply { load(ByteArrayInputStream(file(context).readBytes()), Prefs.certPassword(context).toCharArray()) }
        val alias = ks.aliases().toList().first { ks.isKeyEntry(it) }
        (ks.getCertificate(alias) as X509Certificate).subjectX500Principal.name.removePrefix("CN=")
    }.getOrNull()

    fun socketFactory(context: Context): SSLSocketFactory? {
        cached?.let { return it }
        if (!hasCert(context)) return null
        return build(file(context).readBytes(), Prefs.certPassword(context)).also { cached = it }
    }

    private fun build(bytes: ByteArray, password: String): SSLSocketFactory {
        val pass = password.toCharArray()
        val ks = KeyStore.getInstance("PKCS12").apply { load(ByteArrayInputStream(bytes), pass) }
        val alias = ks.aliases().toList().firstOrNull { ks.isKeyEntry(it) } ?: error("в файле нет ключа")
        // CA сервера ищем по всему файлу: на Android (BouncyCastle) цепочка ключа
        // может быть из одного сертификата телефона, а CA — отдельной записью.
        // Берём только сертификаты-CA (или самоподписанные), не сертификат телефона.
        val all = mutableListOf<X509Certificate>()
        for (a in ks.aliases().toList()) {
            ks.getCertificateChain(a)?.forEach { (it as? X509Certificate)?.let(all::add) }
            (ks.getCertificate(a) as? X509Certificate)?.let(all::add)
        }
        val cas = all.distinctBy { it.encoded.contentHashCode() }
            .filter { it.basicConstraints >= 0 || it.subjectX500Principal == it.issuerX500Principal }
        if (cas.isEmpty()) error("в файле нет сертификата CA (сертификатов: ${all.size})")
        val trust = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null, null)
            cas.forEachIndexed { i, c -> setCertificateEntry("dela-ca-$i", c) }
        }
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(ks, pass) }
        val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply { init(trust) }
        val ctx = SSLContext.getInstance("TLS").apply { init(kmf.keyManagers, tmf.trustManagers, null) }
        return SniSocketFactory(ctx.socketFactory)
    }

    // Сертификат уже проверен своим CA; дополнительно — что это сервер «dela».
    val hostnameVerifier = HostnameVerifier { _, session ->
        runCatching {
            val cert = session.peerCertificates.first() as X509Certificate
            cert.subjectAlternativeNames?.any { it[1] == SERVER_NAME } == true
        }.getOrDefault(false)
    }

    // Подключение по IP: имя «dela» в TLS ставим сами, иначе stunnel отправит в SSH.
    private class SniSocketFactory(private val d: SSLSocketFactory) : SSLSocketFactory() {
        private fun sni(s: Socket): Socket {
            (s as? SSLSocket)?.let { ssl ->
                val p = ssl.sslParameters
                p.serverNames = listOf(SNIHostName(SNI_NAME))
                ssl.sslParameters = p
            }
            return s
        }
        override fun getDefaultCipherSuites(): Array<String> = d.defaultCipherSuites
        override fun getSupportedCipherSuites(): Array<String> = d.supportedCipherSuites
        override fun createSocket(s: Socket?, host: String?, port: Int, autoClose: Boolean): Socket = sni(d.createSocket(s, host, port, autoClose))
        override fun createSocket(host: String?, port: Int): Socket = sni(d.createSocket(host, port))
        override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): Socket = sni(d.createSocket(host, port, localHost, localPort))
        override fun createSocket(host: InetAddress?, port: Int): Socket = sni(d.createSocket(host, port))
        override fun createSocket(address: InetAddress?, port: Int, localAddress: InetAddress?, localPort: Int): Socket = sni(d.createSocket(address, port, localAddress, localPort))
    }
}
