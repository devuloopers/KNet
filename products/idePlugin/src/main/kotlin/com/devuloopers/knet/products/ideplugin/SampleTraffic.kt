package com.devuloopers.knet.products.ideplugin

import com.devuloopers.knet.traffic.id.ExchangeId
import com.devuloopers.knet.traffic.model.ExchangeState
import com.devuloopers.knet.traffic.model.ExchangeTimings
import com.devuloopers.knet.traffic.model.HttpExchangeSnapshot
import com.devuloopers.knet.traffic.model.HttpRequestSnapshot
import com.devuloopers.knet.traffic.model.HttpResponseSnapshot
import com.devuloopers.knet.traffic.model.http.ApplicationProtocol
import com.devuloopers.knet.traffic.model.http.Authority
import com.devuloopers.knet.traffic.model.http.HeaderField
import com.devuloopers.knet.traffic.model.http.HeaderName
import com.devuloopers.knet.traffic.model.http.HttpMethod
import com.devuloopers.knet.traffic.model.http.HttpScheme
import com.devuloopers.knet.traffic.model.http.HttpStatus
import com.devuloopers.knet.traffic.model.http.RequestHead
import com.devuloopers.knet.traffic.model.http.RequestTarget
import com.devuloopers.knet.traffic.model.http.ResponseHead

/** Creates synthetic, body-free exchanges for the opt-in docked UI smoke test. */
internal fun sampleTraffic(): List<HttpExchangeSnapshot> {
    val started = System.currentTimeMillis()
    val protocol = ApplicationProtocol.fromToken("HTTP/2")
    val host = Authority("example.test")
    val scheme = HttpScheme.fromToken("https")
    return (1..30).map { item ->
        val status = if (item % 5 == 0) HttpStatus(404) else HttpStatus(200)
        HttpExchangeSnapshot(
            id = ExchangeId("ide-sample-$item"),
            request = HttpRequestSnapshot(
                RequestHead(
                    method = HttpMethod.GET,
                    target = RequestTarget.Absolute(scheme, host, "/api/items/$item"),
                    protocol = protocol,
                    headers = listOf(HeaderField(HeaderName("Accept"), "application/json")),
                ),
            ),
            response = HttpResponseSnapshot(
                ResponseHead(
                    protocol = protocol,
                    status = status,
                    headers = listOf(HeaderField(HeaderName("Cache-Control"), "no-store")),
                ),
            ),
            state = ExchangeState.COMPLETED,
            timings = ExchangeTimings(firstByteMillis = 16L + item, totalMillis = 24L + item),
            startedAtEpochMillis = started - (item - 1) * 1_000L,
        )
    }
}
