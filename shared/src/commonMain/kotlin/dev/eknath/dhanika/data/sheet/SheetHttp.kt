package dev.eknath.dhanika.data.sheet

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.http.isSuccess

/** A browser follows a redirect itself or shows nothing of it. Elsewhere it is followed here, as Ktor doesn't after a POST. */
internal expect val onlyFollowsRedirects: Boolean

/** Posts to the script of a sheet. Google answers with the address of the answer, which is fetched with a GET. */
class SheetHttp {
    private val client by lazy { // nothing is set up for those who never connect
        HttpClient {
            followRedirects = onlyFollowsRedirects
            expectSuccess = false
            install(HttpTimeout) { connectTimeoutMillis = 15_000; requestTimeoutMillis = 90_000; socketTimeoutMillis = 90_000 } // a first sync is slow
        }
    }

    suspend fun post(address: String, body: String): String {
        var answer: HttpResponse = client.post(address) { contentType(ContentType.Text.Plain); setBody(body) } // plain text, or a browser asks first and Google says no
        repeat(5) {
            if (answer.status.value !in 300..399) return@repeat
            val next = Url(answer.headers[HttpHeaders.Location] ?: throw SheetException(SheetProblem.NotOpen))
            if (next.protocol.name != "https" || next.host != "script.googleusercontent.com" && next.host != "script.google.com") throw SheetException(SheetProblem.NotOpen) // a page to sign in
            answer = client.get(next)
        }
        if (answer.status.value == 429 || answer.status.value >= 500) throw SheetException(SheetProblem.Busy)
        if (!answer.status.isSuccess()) throw SheetException(SheetProblem.NotOpen)
        return answer.bodyAsText()
    }
}
