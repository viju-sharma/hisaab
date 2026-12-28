package site.hisaab.app.auth

import com.clerk.api.Clerk
import com.clerk.api.network.serialization.ClerkResult
import com.clerk.api.session.GetTokenOptions
import com.clerk.api.user.User
import com.clerk.api.user.delete
import com.clerk.api.user.update
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withTimeoutOrNull
import site.hisaab.app.data.Api
import site.hisaab.app.data.ApiException
import site.hisaab.app.data.Prefs
import site.hisaab.app.data.Problem
import site.hisaab.app.data.Tokens

sealed interface AuthState {
  data object Loading : AuthState

  data object SignedOut : AuthState

  /** Nobody has signed in here yet and the sign-in service cannot be reached. */
  data object Unreachable : AuthState

  data class SignedIn(val userId: String) : AuthState
}

class Auth(scope: CoroutineScope, prefs: Prefs) : Tokens {
  /**
   * Clerk needs a moment, and a network, to start. Someone who was signed in when the app last
   * closed is shown their data straight away instead of waiting for it; if the session turns out to
   * have ended, Clerk says so and they are asked to sign in.
   */
  val state: StateFlow<AuthState> =
    combine(Clerk.isInitialized, Clerk.initializationError, Clerk.userFlow, prefs.owner) { ready, error, user, owner ->
        when {
          user != null -> AuthState.SignedIn(user.id)
          ready -> AuthState.SignedOut
          owner != null -> AuthState.SignedIn(owner)
          error != null -> AuthState.Unreachable
          else -> AuthState.Loading
        }
      }
      .stateIn(scope, SharingStarted.Eagerly, AuthState.Loading)

  override suspend fun get(fresh: Boolean): String? {
    if (Clerk.session == null) {
      // Not started yet is a connection problem; started and empty means signed out.
      if (Clerk.isInitialized.value) return null
      Clerk.reinitialize()
      withTimeoutOrNull(START_WAIT_MS) {
        while (Clerk.session == null && !Clerk.isInitialized.value) delay(100)
      }
      if (Clerk.session == null) {
        if (Clerk.isInitialized.value) return null
        throw ApiException(Problem.Offline, Api.OFFLINE)
      }
    }
    return when (val result = Clerk.auth.getToken(GetTokenOptions(skipCache = fresh))) {
      is ClerkResult.Success -> result.value
      is ClerkResult.Failure ->
        if (result.code == 401 || Clerk.session == null) null
        else throw ApiException(Problem.Offline, Api.OFFLINE)
    }
  }

  fun retry() {
    Clerk.reinitialize()
  }

  suspend fun signOut() {
    Clerk.auth.signOut()
  }

  /** Returns a message when it could not be done. */
  suspend fun rename(name: String): String? {
    val user = Clerk.user ?: return Api.OFFLINE
    val first = name.substringBefore(' ')
    val last = name.substringAfter(' ', "")
    return when (val result = user.update(User.UpdateParams(firstName = first, lastName = last))) {
      is ClerkResult.Success -> null
      is ClerkResult.Failure -> result.error?.errors?.firstOrNull()?.longMessage ?: Api.OFFLINE
    }
  }

  /** Returns a message when it could not be done. */
  suspend fun deleteAccount(): String? {
    val user = Clerk.user ?: return Api.OFFLINE
    return when (val result = user.delete()) {
      is ClerkResult.Success -> null
      is ClerkResult.Failure -> result.error?.errors?.firstOrNull()?.longMessage ?: Api.OFFLINE
    }
  }

  private companion object {
    const val START_WAIT_MS = 8_000L
  }
}
