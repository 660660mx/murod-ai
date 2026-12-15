package uz.m1.core

import java.net.URLEncoder

/** Manzil satriga yozilgan matn: sayt manzilimi yoki qidiruvmi. */
object AddressInput {
    private val scheme = Regex("^https?://\\S+$", RegexOption.IGNORE_CASE)
    private val host = Regex(
        "^(localhost|\\d{1,3}(\\.\\d{1,3}){3}|([\\p{L}\\p{N}]([\\p{L}\\p{N}-]*[\\p{L}\\p{N}])?\\.)+\\p{L}{2,})(:\\d{1,5})?([/?#]\\S*)?$",
        RegexOption.IGNORE_CASE,
    )
    private val local = Regex("^(localhost|\\d{1,3}(\\.\\d{1,3}){3})([:/?#].*)?$", RegexOption.IGNORE_CASE)

    fun toUrl(input: String, searchPrefix: String = "https://www.google.com/search?q="): String? {
        val text = input.trim()
        return when {
            text.isEmpty() -> null
            scheme.matches(text) -> text
            host.matches(text) -> (if (local.matches(text)) "http://" else "https://") + text
            else -> searchPrefix + URLEncoder.encode(text, "UTF-8")
        }
    }
}
