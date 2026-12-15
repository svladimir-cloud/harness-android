package ru.harness.dela

import org.junit.Assert.assertEquals
import org.junit.Test

// Разбор ответа сервера в MtlsHttp: длина, chunked, без длины.
class HttpParseTest {
    private fun parse(raw: String) = MtlsHttp.readResponse(raw.byteInputStream(Charsets.UTF_8))

    @Test
    fun contentLength() {
        val body = """{"error":"нет дела #1"}"""
        val r = parse("HTTP/1.1 400 Bad Request\r\ncontent-type: application/json\r\ncontent-length: ${body.toByteArray().size}\r\n\r\n$body")
        assertEquals(400, r.code)
        assertEquals(body, r.body)
    }

    @Test
    fun chunked() {
        val r = parse("HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\n5\r\n{\"ok\"\r\n6\r\n:true}\r\n0\r\n\r\n")
        assertEquals(200, r.code)
        assertEquals("{\"ok\":true}", r.body)
    }

    @Test
    fun untilClose() {
        val r = parse("HTTP/1.1 201 Created\r\nConnection: close\r\n\r\n{}")
        assertEquals(201, r.code)
        assertEquals("{}", r.body)
    }
}
