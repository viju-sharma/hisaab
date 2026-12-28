package site.hisaab.app.data

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** One thing the app can read, and where its last copy is kept. */
class Endpoint<T>(val path: String, val reader: DeserializationStrategy<T>)

object Endpoints {
  val home = Endpoint("home", HomeData.serializer())
  val me = Endpoint("me", Me.serializer())
  val people = Endpoint("people", ListSerializer(PersonBalance.serializer()))
  val activity = Endpoint("activity", ListSerializer(ActivityItem.serializer()))
  val inbox = Endpoint("notifications", Inbox.serializer())

  fun group(id: String) = Endpoint("groups/$id", GroupPage.serializer())

  fun ledger(id: String) = Endpoint("groups/$id/expenses", Ledger.serializer())

  fun groupActivity(id: String) = Endpoint("groups/$id/activity", ListSerializer(ActivityItem.serializer()))

  fun recurring(id: String) = Endpoint("groups/$id/recurring", ListSerializer(RecurringItem.serializer()))

  fun categories(id: String) = Endpoint("groups/$id/categories", ListSerializer(Category.serializer()))

  fun expense(id: String) = Endpoint("expenses/$id", ExpenseDetail.serializer())

  fun invite(code: String) = Endpoint("invites/$code", InvitePreview.serializer())
}

sealed interface Outcome {
  /** The server has it. */
  data object Sent : Outcome

  /** Safe on this phone; it will be sent when there is a connection. */
  data object Queued : Outcome

  data class Refused(val message: String) : Outcome
}

/**
 * Screens read from the phone and never wait for the network. [refresh] brings the copy up to date;
 * everything the user creates goes through the outbox, so a dropped connection cannot lose it.
 */
class Repository(
  private val api: Api,
  private val dao: StoreDao,
  private val scope: CoroutineScope,
  private val scheduleSend: () -> Unit,
) {
  private val sending = Mutex()
  /** Bumped by every change, so an answer that was already on its way is not saved over it. */
  private val epoch = AtomicLong()
  private val parsed = ConcurrentHashMap<String, Any>()

  val outbox: Flow<List<Pending>> = dao.observeOutbox()

  /** What a screen can draw on its very first frame, if it has been read since the app started. */
  @Suppress("UNCHECKED_CAST") fun <T> peek(endpoint: Endpoint<T>): T? = parsed[endpoint.path] as T?

  fun <T> observe(endpoint: Endpoint<T>): Flow<T?> =
    dao.observe(endpoint.path).distinctUntilChanged().map { entry ->
      val value = entry?.let {
        try {
          HisaabJson.decodeFromString(endpoint.reader, it.json)
        } catch (_: SerializationException) {
          // Written by another version of the app. The refresh behind it replaces it.
          null
        } catch (_: IllegalArgumentException) {
          null
        }
      }
      if (value == null) parsed.remove(endpoint.path) else parsed[endpoint.path] = value
      value
    }.flowOn(Dispatchers.Default)

  suspend fun refresh(endpoint: Endpoint<*>) {
    repeat(2) { attempt ->
      val started = epoch.get()
      val json =
        try {
          api.get(endpoint.path)
        } catch (error: ApiException) {
          // Gone or no longer ours to see: the copy must not outlive the permission.
          if (error.problem == Problem.NotFound || error.problem == Problem.Forbidden) dao.forget(endpoint.path)
          throw error
        }
      if (started == epoch.get() || attempt == 1) {
        dao.save(Cached(endpoint.path, json.toString(), System.currentTimeMillis()))
        return
      }
    }
  }

  suspend fun <T> fetch(endpoint: Endpoint<T>): T =
    HisaabJson.decodeFromJsonElement(endpoint.reader, api.get(endpoint.path))

  // --- Created offline or online -------------------------------------------------------------

  suspend fun addExpense(input: ExpenseInput): Outcome =
    submit(
      Pending(
        id = input.id!!,
        kind = Pending.EXPENSE,
        path = "expenses",
        body = HisaabJson.encodeToString(ExpenseInput.serializer(), input),
        groupId = input.groupId,
        parentId = null,
        title = input.description,
        amountMinor = input.amountMinor,
        currency = input.currency,
        createdAt = System.currentTimeMillis(),
      )
    )

  suspend fun addPayment(input: PaymentInput, title: String): Outcome =
    submit(
      Pending(
        id = input.id,
        kind = Pending.PAYMENT,
        path = "settlements",
        body = HisaabJson.encodeToString(PaymentInput.serializer(), input),
        groupId = input.groupId,
        parentId = null,
        title = title,
        amountMinor = input.amountMinor,
        currency = input.currency,
        createdAt = System.currentTimeMillis(),
      )
    )

  suspend fun addComment(groupId: String, expenseId: String, input: CommentInput): Outcome =
    submit(
      Pending(
        id = input.id,
        kind = Pending.COMMENT,
        path = "expenses/$expenseId/comments",
        body = HisaabJson.encodeToString(CommentInput.serializer(), input),
        groupId = groupId,
        parentId = expenseId,
        title = input.body,
        amountMinor = 0,
        currency = "INR",
        createdAt = System.currentTimeMillis(),
      )
    )

  /**
   * Saved first, then sent. Waits briefly so a refusal can be shown while the form is still open;
   * after that it carries on in the background and the user is not held up.
   */
  private suspend fun submit(entry: Pending): Outcome {
    dao.enqueue(entry)
    scheduleSend()
    val attempt = scope.async { flush() }
    withTimeoutOrNull(FOREGROUND_WAIT_MS) { attempt.await() }

    val after = dao.pending(entry.id) ?: return Outcome.Sent
    val reason = after.failure ?: return Outcome.Queued
    dao.remove(entry.id)
    return Outcome.Refused(reason)
  }

  /** Sends everything waiting, oldest first. True when nothing is left that a retry could fix. */
  suspend fun flush(): Boolean =
    sending.withLock {
      for (entry in dao.unsent()) {
        try {
          api.send("POST", entry.path, entry.body)
          changed(entry.groupId, entry.parentId)
          dao.remove(entry.id)
        } catch (error: ApiException) {
          when {
            error.problem == Problem.SignedOut -> return false
            error.problem == Problem.Offline -> return false
            // One entry the server keeps failing on must not hold up the rest for ever.
            error.problem.worthRetrying && entry.attempts < MAX_ATTEMPTS -> {
              dao.markAttempt(entry.id, null)
              return false
            }
            else -> dao.markAttempt(entry.id, error.message)
          }
        }
      }
      true
    }

  suspend fun retry(id: String) {
    dao.retry(id)
    scheduleSend()
    scope.launch { flush() }
  }

  suspend fun discard(id: String) = dao.remove(id)

  // --- Needs a connection --------------------------------------------------------------------

  suspend fun updateExpense(id: String, input: ExpenseInput) {
    val body = HisaabJson.encodeToString(ExpenseInput.serializer(), input)
    change("PUT", "expenses/$id", body, input.groupId, id)
  }

  suspend fun deleteExpense(id: String, groupId: String) {
    change("DELETE", "expenses/$id", null, groupId, null)
    dao.forget("expenses/$id")
  }

  suspend fun restoreExpense(id: String, groupId: String) =
    change("POST", "expenses/$id/restore", null, groupId, id)

  suspend fun deletePayment(id: String, groupId: String) =
    change("DELETE", "settlements/$id", null, groupId, null)

  suspend fun createGroup(input: GroupInput): String {
    val result = api.send("POST", "groups", HisaabJson.encodeToString(GroupInput.serializer(), input))
    val id = (result as JsonObject).getValue("groupId").jsonPrimitive.content
    changed(id, null)
    return id
  }

  suspend fun updateGroup(id: String, input: GroupInput) =
    change("PATCH", "groups/$id", HisaabJson.encodeToString(GroupInput.serializer(), input), id, null)

  suspend fun setSimplify(id: String, on: Boolean) =
    change("PATCH", "groups/$id", json { put("simplifyDebts", on) }, id, null)

  suspend fun joinGroup(code: String): String {
    val result = api.send("POST", "groups/join", json { put("code", code) })
    val id = (result as JsonObject).getValue("groupId").jsonPrimitive.content
    changed(id, null)
    return id
  }

  suspend fun leaveGroup(id: String) {
    api.send("POST", "groups/$id/leave", null)
    epoch.incrementAndGet()
    dao.forgetUnder("groups/$id")
    refreshQuietly(Endpoints.home, Endpoints.people)
  }

  suspend fun setArchived(id: String, archived: Boolean) =
    change("POST", "groups/$id/${if (archived) "archive" else "unarchive"}", null, id, null)

  suspend fun rotateInvite(id: String) = change("POST", "groups/$id/invites", null, id, null)

  suspend fun removeMember(groupId: String, userId: String) =
    change("DELETE", "groups/$groupId/members/$userId", null, groupId, null)

  suspend fun setRole(groupId: String, userId: String, role: String) =
    change("PATCH", "groups/$groupId/members/$userId", json { put("role", role) }, groupId, null)

  suspend fun transferOwnership(groupId: String, userId: String) =
    change("POST", "groups/$groupId/members/$userId/owner", null, groupId, null)

  suspend fun remind(groupId: String, userId: String) {
    api.send("POST", "groups/$groupId/members/$userId/remind", null)
  }

  suspend fun addRecurring(input: RecurringInput) {
    api.send("POST", "recurring", HisaabJson.encodeToString(RecurringInput.serializer(), input))
    epoch.incrementAndGet()
    refreshQuietly(Endpoints.recurring(input.groupId))
  }

  suspend fun setRecurringPaused(id: String, groupId: String, paused: Boolean) {
    api.send("PATCH", "recurring/$id", json { put("paused", paused) })
    epoch.incrementAndGet()
    refresh(Endpoints.recurring(groupId))
  }

  suspend fun deleteRecurring(id: String, groupId: String) {
    api.send("DELETE", "recurring/$id", null)
    epoch.incrementAndGet()
    refresh(Endpoints.recurring(groupId))
  }

  suspend fun setPreference(key: String, value: JsonPrimitive) {
    api.send("PATCH", "me", buildJsonObject { put(key, value) }.toString())
    epoch.incrementAndGet()
    refresh(Endpoints.me)
  }

  suspend fun markAllRead() {
    api.send("POST", "notifications/read", null)
    epoch.incrementAndGet()
    refreshQuietly(Endpoints.inbox, Endpoints.home)
  }

  suspend fun markRead(id: String) {
    api.send("POST", "notifications/$id/read", null)
    epoch.incrementAndGet()
    refreshQuietly(Endpoints.inbox, Endpoints.home)
  }

  suspend fun registerDevice(token: String) {
    api.send("PUT", "devices", json { put("token", token) })
  }

  suspend fun removeDevice(token: String) {
    api.send("DELETE", "devices", json { put("token", token) })
  }

  suspend fun clear() {
    epoch.incrementAndGet()
    parsed.clear()
    dao.clearCache()
    dao.clearOutbox()
  }

  private suspend fun change(method: String, path: String, body: String?, groupId: String, expenseId: String?) {
    api.send(method, path, body)
    changed(groupId, expenseId)
  }

  /** Everything a change to one group can alter. Awaited for the group, the rest in passing. */
  private suspend fun changed(groupId: String, expenseId: String?) {
    epoch.incrementAndGet()
    val direct = listOfNotNull(Endpoints.group(groupId), Endpoints.ledger(groupId), expenseId?.let(Endpoints::expense))
    direct.map { endpoint -> scope.async { refreshIgnoringFailure(endpoint) } }.forEach { it.await() }
    refreshQuietly(Endpoints.home, Endpoints.people, Endpoints.activity)
  }

  private fun refreshQuietly(vararg endpoints: Endpoint<*>) {
    endpoints.forEach { endpoint -> scope.launch { refreshIgnoringFailure(endpoint) } }
  }

  /** The change itself succeeded; a failed re-read only means the copy is briefly old. */
  private suspend fun refreshIgnoringFailure(endpoint: Endpoint<*>) {
    try {
      refresh(endpoint)
    } catch (_: ApiException) {}
  }

  private inline fun json(build: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit): String =
    buildJsonObject(build).toString()

  private companion object {
    const val FOREGROUND_WAIT_MS = 6_000L
    const val MAX_ATTEMPTS = 8
  }
}

