package site.hisaab.app.core

import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/**
 * Money is always a whole number of a currency's minor unit, never a float. This mirrors
 * lib/money.ts and is tested against answers generated from it (money-fixtures.json).
 */
data class Currency(val code: String, val name: String, val symbol: String, val exponent: Int = 2)

val CURRENCIES =
  listOf(
    Currency("INR", "Indian Rupee", "₹"),
    Currency("USD", "US Dollar", "$"),
    Currency("EUR", "Euro", "€"),
    Currency("GBP", "British Pound", "£"),
    Currency("AED", "UAE Dirham", "AED\u00A0"),
    Currency("SGD", "Singapore Dollar", "SGD\u00A0"),
    Currency("AUD", "Australian Dollar", "A$"),
    Currency("CAD", "Canadian Dollar", "CA$"),
    Currency("JPY", "Japanese Yen", "JP¥", exponent = 0),
    Currency("CHF", "Swiss Franc", "CHF\u00A0"),
    Currency("THB", "Thai Baht", "THB\u00A0"),
    Currency("MYR", "Malaysian Ringgit", "MYR\u00A0"),
    Currency("IDR", "Indonesian Rupiah", "IDR\u00A0"),
    Currency("LKR", "Sri Lankan Rupee", "LKR\u00A0"),
    Currency("NPR", "Nepalese Rupee", "NPR\u00A0"),
    Currency("SAR", "Saudi Riyal", "SAR\u00A0"),
    Currency("QAR", "Qatari Riyal", "QAR\u00A0"),
    Currency("NZD", "New Zealand Dollar", "NZ$"),
    Currency("ZAR", "South African Rand", "ZAR\u00A0"),
    Currency("CNY", "Chinese Yuan", "CN¥"),
  )

private val BY_CODE = CURRENCIES.associateBy { it.code }

fun currencyOf(code: String): Currency =
  BY_CODE[code] ?: Currency(code, code, "$code\u00A0")

/** The largest amount the server's integer columns accept. */
const val MAX_AMOUNT_MINOR = 2_000_000_000L

object Money {
  private val symbols = DecimalFormatSymbols(Locale.ENGLISH)

  fun format(minor: Long, code: String, signed: Boolean = false): String {
    val currency = currencyOf(code)
    val number = plain(abs(minor), currency)
    val dot = number.indexOf('.')
    val whole = if (dot < 0) number else number.substring(0, dot)
    val text = currency.symbol + groupIndian(whole) + if (dot < 0) "" else number.substring(dot)
    return when {
      minor < 0 -> "-$text"
      signed && minor > 0 -> "+$text"
      else -> text
    }
  }

  /** What an amount field starts with: no symbol, no grouping. */
  fun toInput(minor: Long, code: String): String =
    if (minor == 0L) "" else plain(minor, currencyOf(code))

  fun parse(input: String, code: String): Long? {
    val text = input.trim().filterNot { it == ',' || it == '₹' || it.isWhitespace() }
    if (text.isEmpty() || !AMOUNT.matches(text)) return null
    val exponent = currencyOf(code).exponent
    val parts = text.removePrefix("-").split(".")
    val whole = parts[0].ifEmpty { "0" }
    if (whole.length > 15) return null
    val fraction = parts.getOrElse(1) { "" }.padEnd(exponent, '0').take(exponent)
    val minor = (whole + fraction).toLong()
    return if (text.startsWith("-")) -minor else minor
  }

  private fun plain(minor: Long, currency: Currency): String {
    val unit = pow10(currency.exponent)
    if (minor % unit == 0L) return (minor / unit).toString()
    return BigDecimal.valueOf(minor, currency.exponent).toPlainString()
  }

  private fun pow10(exponent: Int): Long {
    var result = 1L
    repeat(exponent) { result *= 10 }
    return result
  }

  /** Lakh and crore grouping: 1,20,000 rather than 120,000. */
  private fun groupIndian(digits: String): String {
    if (digits.length <= 3) return digits
    val tail = digits.takeLast(3)
    val head = digits.dropLast(3)
    val first = head.length % 2
    val pairs = head.drop(first).chunked(2)
    return (listOfNotNull(head.take(first).ifEmpty { null }) + pairs + tail).joinToString(",")
  }

  fun rate(value: Double): String = DecimalFormat("0.########", symbols).format(value)

  private val AMOUNT = Regex("-?\\d*(\\.\\d*)?")
}
