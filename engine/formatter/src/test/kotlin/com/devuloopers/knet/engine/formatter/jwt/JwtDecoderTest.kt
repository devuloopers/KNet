package com.devuloopers.knet.engine.formatter.jwt

import kotlin.io.encoding.Base64
import kotlin.test.*
import kotlin.time.Instant

class JwtDecoderTest {
    private fun encode(text: String) = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(text.toByteArray())
    private fun token(header: String, payload: String = "{}", signature: String = "AQ") =
        "${encode(header)}.${encode(payload)}.$signature"
    private val header = """{"alg":"RS256"}"""

    @Test fun `raw and bearer results match without requiring typ or exp`() {
        val jwt = token(header, """{"sub":"नमस्ते","iat":-0.5,"nbf":123.75}""")
        val decoded = assertIs<JwtInspection.Signed>(JwtDecoder.inspect(jwt))
        assertEquals(decoded.payload, assertIs<JwtInspection.Signed>(JwtDecoder.inspect("  bEaReR   $jwt ")).payload)
        assertContains(decoded.payload, "नमस्ते")
        assertEquals(Instant.fromEpochMilliseconds(-500), decoded.dates[JwtDateClaim.IssuedAt])
        assertEquals(Instant.fromEpochMilliseconds(123750), decoded.dates[JwtDateClaim.NotBefore])
        assertFalse(decoded.dates.containsKey(JwtDateClaim.Expiration))
    }

    @Test fun `untrusted strings invalid JSON invalid UTF8 and incomplete credentials have no preview`() {
        val cases = listOf("hello world", "abc.def.ghi", "some-session-id", token("[]"), token("{}"), token("""{"alg":5}"""),
            token(header, "[]"), token(header, "{} trailing"), token(header, """{"sub":1,"sub":2}"""),
            token(header, signature = ""), token(header, signature = "@@"), token(header, signature = "A"),
            token("""{"alg":"none"}"""), token("""{"alg":"HS256","b64":false}"""),
            "${encode(header)}._w.AQ", token(header, "[".repeat(100) + "]".repeat(100)))
        for (input in cases) assertSame(JwtInspection.Unrecognized, JwtDecoder.inspect(input))
        assertSame(JwtInspection.TooLarge, JwtDecoder.inspect("x".repeat(JwtDecoder.MAX_TOKEN_LENGTH + 1)))
    }

    @Test fun `explicit results distinguish unsigned and encrypted from signed claims`() {
        assertSame(JwtInspection.Unsigned, JwtDecoder.inspect(token("""{"alg":"none"}""", signature = "")))
        val jwe = encode("""{"alg":"dir","enc":"A256GCM"}""") + "..AQ.AQ.AQ"
        assertSame(JwtInspection.Encrypted, JwtDecoder.inspect(jwe))
        assertSame(JwtInspection.Unrecognized, JwtDecoder.inspect(encode(header) + "..AQ.AQ.AQ"))
    }

    @Test fun `malformed numeric dates leave other claims readable`() {
        val value = JwtDecoder.inspect(token(header, """{"exp":"123","iat":null,"nbf":1e80}"""))
        val dates = assertIs<JwtInspection.Signed>(value).dates
        assertEquals(JwtDateClaim.entries.associateWith { null }, dates)
    }
}
