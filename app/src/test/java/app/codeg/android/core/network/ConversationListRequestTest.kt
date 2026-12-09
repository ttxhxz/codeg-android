package app.codeg.android.core.network

import app.codeg.android.core.model.ListConversationsBody
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** AC-26: the client-side completed toggle never leaks a `status` into the list request. */
class ConversationListRequestTest {

    @Test
    fun `the no-argument list body carries no status selector`() {
        val encoded = CodegJson.request.encodeToString(ListConversationsBody())
        assertFalse("unexpected status in $encoded", encoded.contains("status"))
        assertEquals("{}", encoded)
    }

    @Test
    fun `listConversations sends the unchanged body with no status`() = runTest {
        var body = ""
        val engine = MockEngine { req ->
            body = (req.body as io.ktor.http.content.TextContent).text
            respond(ByteReadChannel("[]"), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val client = CodegClient("https://example.test", "tok", HttpClient(engine))
        assertEquals(emptyList<Any>(), client.listConversations())
        assertFalse("unexpected status in $body", body.contains("status"))
    }
}
