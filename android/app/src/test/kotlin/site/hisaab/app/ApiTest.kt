package site.hisaab.app

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import site.hisaab.app.data.Api
import site.hisaab.app.data.ApiException
import site.hisaab.app.data.Problem

class ApiTest {
  private val server = MockWebServer()
  private val asked = mutableListOf<Boolean>()
  private lateinit var api: Api

  @Before
  fun start() {
    server.start()
    api = Api(server.url("/").toString().trimEnd('/'), { fresh -> asked += fresh; if (fresh) "new" else "old" }, "test")
  }

  @After fun stop() = server.close()

  private fun reply(code: Int, body: String) = server.enqueue(MockResponse.Builder().code(code).body(body).build())

  private fun problem(block: suspend () -> Unit): ApiException {
    try {
      runBlocking { block() }
    } catch (error: ApiException) {
      return error
    }
    fail("expected a failure")
    throw IllegalStateException()
  }

  @Test
  fun `asks once for a new token when the old one is refused`() = runTest {
    reply(401, """{"error":{"code":"unauthenticated","message":"x"}}""")
    reply(200, """{"data":{"ok":true}}""")
    assertEquals("""{"ok":true}""", api.get("me").toString())
    assertEquals(listOf(false, true), asked)
    assertEquals("Bearer old", server.takeRequest().headers["Authorization"])
    assertEquals("Bearer new", server.takeRequest().headers["Authorization"])
  }

  @Test
  fun `the session has ended only when a new token is refused too`() {
    repeat(2) { reply(401, "{}") }
    assertEquals(Problem.SignedOut, problem { api.get("me") }.problem)
    assertTrue(api.sessionEnded.value)
    reply(200, "{\"data\":1}")
    runBlocking { api.get("me") }
    assertEquals(false, api.sessionEnded.value)
  }

  @Test
  fun `says what went wrong and whether to try again`() {
    reply(400, """{"error":{"code":"rejected","message":"Settle up first."}}""")
    problem { api.send("POST", "x", null) }.let {
      assertEquals(Problem.Rejected, it.problem)
      assertEquals("Settle up first.", it.message)
    }
    reply(422, """{"error":{"code":"invalid","message":"Check","fieldErrors":{"name":["Give it a name."]}}}""")
    assertEquals("Give it a name.", problem { api.send("POST", "x", null) }.message)
    reply(409, "{}")
    assertEquals(Problem.Conflict, problem { api.send("PUT", "x", null) }.problem)
    reply(502, "<html>Bad gateway</html>")
    assertTrue(problem { api.send("POST", "x", null) }.problem.worthRetrying)
  }

  @Test
  fun `a Wi-Fi sign-in page is not mistaken for data`() {
    repeat(2) { reply(200, "<html>Welcome to Airport WiFi</html>") }
    assertEquals(Problem.Offline, problem { api.get("home") }.problem)
  }

  @Test
  fun `a dead server is reported as offline`() {
    server.close()
    assertEquals(Problem.Offline, problem { api.get("home") }.problem)
  }
}
