package com.haru.math.data

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod

internal actual suspend fun executeBffRequest(
    request: BffRawRequest,
    client: HttpClient,
): BffRawResponse {
    val response = client.request(request.url) {
        method = when (request.method) {
            BffHttpMethod.GET -> HttpMethod.Get
            BffHttpMethod.POST -> HttpMethod.Post
        }
        request.headers.forEach { (name, value) -> header(name, value) }
        request.body?.let { setBody(it) }
    }
    return BffRawResponse(
        status = response.status.value,
        body = response.bodyAsText(),
    )
}
