package site.hisaab.app.core

import java.security.SecureRandom

/**
 * Row ids are made here, in the server's own format, before anything is sent. A request that is
 * repeated after a dropped connection carries the same id, so it can only ever create one row.
 */
object Ids {
  private const val ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyz"
  private val random = SecureRandom()

  fun new(now: Long = System.currentTimeMillis()): String = buildString {
    append('c')
    append(now.toString(36).padStart(8, '0').takeLast(8))
    while (length < 25) append(ALPHABET[random.nextInt(ALPHABET.length)])
  }
}
