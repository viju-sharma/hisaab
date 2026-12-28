package site.hisaab.app.data

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/** Why a request failed, in terms of what to do about it. */
enum class Problem(val worthRetrying: Boolean = false) {
  /** No connection, or it dropped. Nothing is known about whether the server acted. */
  Offline(worthRetrying = true),
  /** The server is having trouble, not the user. */
  Server(worthRetrying = true),
  SignedOut,
  Forbidden,
  NotFound,
  /** Changed by someone else since it was loaded. */
  Conflict,
  /** The server understood and said no; its message says why. */
  Rejected,
}

class ApiException(val problem: Problem, message: String) : Exception(message)

/** Supplies the session token. `fresh` asks for a new one after the server refused the last. */
fun interface Tokens {
  suspend fun get(fresh: Boolean): String?
}

class Api(private val baseUrl: String, private val tokens: Tokens, versionName: String) {
  private val agent = "HisaabAndroid/$versionName"

  /** True once a request is refused even with a new token, which only signing in again can fix. */
  val sessionEnded = MutableStateFlow(false)

  private val client =
    OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      // The whole exchange. Without it a connection that trickles never ends.
      .callTimeout(30, TimeUnit.SECONDS)
      .build()

  suspend fun get(path: String): JsonElement =
    try {
      send("GET", path, null)
    } catch (error: ApiException) {
      // Reads are safe to repeat, and a phone waking up often loses its first request.
      if (error.problem != Problem.Offline) throw error
      send("GET", path, null)
    }

  suspend fun send(method: String, path: String, body: String?): JsonElement =
    try {
      var reply = attempt(method, path, body, fresh = false)
      if (reply.code == 401) reply = attempt(method, path, body, fresh = true)
      reply.unwrap().also { sessionEnded.value = false }
    } catch (error: ApiException) {
      if (error.problem == Problem.SignedOut) sessionEnded.value = true
      throw error
    }

  private class Reply(val code: Int, val text: String)

  private suspend fun attempt(method: String, path: String, body: String?, fresh: Boolean): Reply {
    val token = tokens.get(fresh) ?: throw ApiException(Problem.SignedOut, SIGNED_OUT)
    val request =
      Request.Builder()
        .url("$baseUrl/api/v1/$path")
        .header("Authorization", "Bearer $token")
        .header("Accept", "application/json")
        .header("User-Agent", agent)
        .method(method, if (method == "GET") null else (body ?: "{}").toRequestBody(JSON))
        .build()
    return try {
      withContext(Dispatchers.IO) {
        client.newCall(request).await().use { Reply(it.code, it.body.string()) }
      }
    } catch (_: IOException) {
      throw ApiException(Problem.Offline, OFFLINE)
    }
  }

  private fun Reply.unwrap(): JsonElement {
    if (code in 200..299) {
      return try {
        HisaabJson.decodeFromString<Envelope>(text).data ?: JsonNull
      } catch (_: SerializationException) {
        // A sign-in page on public Wi-Fi answers 200 with HTML.
        throw ApiException(Problem.Offline, CAPTIVE)
      }
    }
    val error =
      try {
        HisaabJson.decodeFromString<Envelope>(text).error
      } catch (_: SerializationException) {
        null
      }
    val problem =
      when (code) {
        401 -> Problem.SignedOut
        403 -> Problem.Forbidden
        404 -> Problem.NotFound
        408, 429 -> Problem.Server
        409 -> Problem.Conflict
        in 400..499 -> Problem.Rejected
        else -> Problem.Server
      }
    val message = error?.fieldErrors?.values?.firstOrNull()?.firstOrNull() ?: error?.message
    throw ApiException(problem, message ?: SERVER)
  }

  @Serializable
  private data class Envelope(val data: JsonElement? = null, val error: Failure? = null)

  @Serializable
  private data class Failure(val message: String? = null, val fieldErrors: Map<String, List<String>>? = null)

  companion object {
    private val JSON = "application/json; charset=utf-8".toMediaType()
    const val OFFLINE = "You're offline. Check your connection and try again."
    const val CAPTIVE = "This network needs you to sign in before it lets you online."
    const val SERVER = "Hisaab is having trouble right now. Please try again shortly."
    const val SIGNED_OUT = "Your session has ended. Sign in again to continue."
  }
}

private suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
  continuation.invokeOnCancellation { cancel() }
  enqueue(
    object : Callback {
      override fun onFailure(call: Call, e: IOException) {
        if (continuation.isActive) continuation.resumeWithException(e)
      }

      override fun onResponse(call: Call, response: Response) {
        continuation.resume(response) { _, value, _ -> value.close() }
      }
    }
  )
}
