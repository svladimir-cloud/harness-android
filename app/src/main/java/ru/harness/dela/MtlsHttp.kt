package ru.harness.dela

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

// Свой маленький HTTP/1.1 поверх TLS для входа по mTLS.
//
// Зачем: stunnel на 443 отличает приложение от SSH только по имени «dela» в TLS
// (SNI). HttpsURLConnection на Android (OkHttp внутри) при адресе-IP сам
// переписывает имя в TLS — и сервер отвечает сертификатом SSH («Trust anchor
// for certification path not found»). Здесь соединение открывается к IP, а TLS —
// с именем «dela.harness», как в проверке `openssl s_client -servername dela.harness`.
object MtlsHttp {

    class Response(val code: Int, val body: String)

    fun request(base: String, factory: SSLSocketFactory, method: String, path: String, headers: Map<String, String>, body: ByteArray?): Response {
        val uri = URI(base)
        val host = uri.host ?: throw ApiException("Неверный адрес сервера: $base")
        val port = if (uri.port > 0) uri.port else 443
        val plain = Socket()
        try {
            plain.connect(InetSocketAddress(host, port), 10_000)
            plain.soTimeout = 45_000
        } catch (e: Exception) {
            plain.close()
            throw ApiException("Нет связи с сервером ($host:$port)")
        }
        // Имя «dela.harness» передаётся в TLS вместо IP: по нему stunnel выбирает приложение.
        val ssl = factory.createSocket(plain, Tls.SNI_NAME, port, true) as SSLSocket
        try {
            ssl.sslParameters = ssl.sslParameters.apply { serverNames = listOf(SNIHostName(Tls.SNI_NAME)) }
            try {
                ssl.startHandshake()
            } catch (e: SSLHandshakeException) {
                throw ApiException(handshakeMessage(e))
            }
            if (!Tls.hostnameVerifier.verify(Tls.SERVER_NAME, ssl.session)) throw ApiException("Сервер ответил не своим сертификатом (нет имени «dela»)")
            val head = StringBuilder()
                .append("$method ${uri.rawPath.trimEnd('/')}$path HTTP/1.1\r\n")
                .append("Host: ${Tls.SERVER_NAME}\r\n")
                .append("Connection: close\r\n")
            for ((k, v) in headers) head.append("$k: $v\r\n")
            if (body != null) head.append("Content-Type: application/json; charset=utf-8\r\nContent-Length: ${body.size}\r\n")
            head.append("\r\n")
            val out = ssl.outputStream
            out.write(head.toString().toByteArray(Charsets.UTF_8))
            if (body != null) out.write(body)
            out.flush()
            return readResponse(BufferedInputStream(ssl.inputStream))
        } finally {
            runCatching { ssl.close() }
        }
    }

    private fun handshakeMessage(e: SSLHandshakeException): String {
        val all = generateSequence<Throwable>(e) { it.cause }.joinToString(" ") { it.message.orEmpty() }
        return when {
            "Trust anchor" in all || "certification path" in all -> "Сервер ответил чужим сертификатом: проверьте адрес и что в stunnel стоит sni = ssh:${Tls.SNI_NAME}"
            "certificate required" in all || "CERTIFICATE_REQUIRED" in all || "bad certificate" in all ->
                "Сервер не принял сертификат телефона: загрузите phone.p12 заново"
            else -> "Ошибка TLS: ${e.message}"
        }
    }

    private fun readLine(input: InputStream): String? {
        val buf = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b == -1) return if (buf.size() == 0) null else buf.toString(Charsets.UTF_8.name())
            if (b == '\n'.code) return buf.toString(Charsets.UTF_8.name()).trimEnd('\r')
            buf.write(b)
        }
    }

    internal fun readResponse(input: InputStream): Response {
        val status = readLine(input) ?: throw ApiException("Сервер закрыл соединение без ответа")
        val code = status.split(' ').getOrNull(1)?.toIntOrNull() ?: throw ApiException("Непонятный ответ сервера")
        val headers = mutableMapOf<String, String>()
        while (true) {
            val line = readLine(input) ?: break
            if (line.isEmpty()) break
            val i = line.indexOf(':')
            if (i > 0) headers[line.substring(0, i).trim().lowercase()] = line.substring(i + 1).trim()
        }
        val bytes = when {
            headers["transfer-encoding"]?.contains("chunked", ignoreCase = true) == true -> {
                val out = ByteArrayOutputStream()
                while (true) {
                    val size = readLine(input)?.substringBefore(';')?.trim()?.toIntOrNull(16) ?: break
                    if (size == 0) break
                    out.write(readExactly(input, size))
                    readLine(input)
                }
                out.toByteArray()
            }
            headers["content-length"] != null -> readExactly(input, headers.getValue("content-length").toInt())
            else -> input.readBytes()
        }
        return Response(code, bytes.toString(Charsets.UTF_8))
    }

    private fun readExactly(input: InputStream, n: Int): ByteArray {
        val out = ByteArray(n)
        var off = 0
        while (off < n) {
            val r = input.read(out, off, n - off)
            if (r == -1) break
            off += r
        }
        return if (off == n) out else out.copyOf(off)
    }
}
