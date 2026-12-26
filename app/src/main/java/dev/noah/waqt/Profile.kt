package dev.noah.waqt

import org.json.JSONObject

/**
 * A reader, as the app knows them.
 *
 * There is no email field and there never will be: the address stays with the
 * provider that signed them in. What the app keeps is the number we minted, the
 * name they chose, and which provider vouched for them.
 */
data class Profile(
    val number: Int,
    val displayName: String,
    val provider: String
) {
    /** How the number is shown, everywhere: No. 000042. */
    val label: String get() = Numbers.display(number)

    companion object {

        /** Parse what the backend returns. A missing or nonsense number is not a profile. */
        fun from(json: String): Profile? {
            return try {
                val o = JSONObject(json)
                val n = o.optInt("number", 0)
                val name = o.optString("displayName").trim()
                if (n < 1 || name.isEmpty()) return null
                Profile(n, name, o.optString("provider"))
            } catch (e: Exception) {
                null
            }
        }
    }
}

/**
 * The numbers are ours to mint and they are the only number the app will ever
 * give a reader. Sequential from one, never reused, six digits with the zeros
 * kept in front, so it reads as a place in the order of readers rather than a
 * count of anything.
 */
object Numbers {

    const val FIRST = 1

    fun display(number: Int): String {
        if (number < FIRST) return ""
        val digits = number.toString()
        val padded = if (digits.length < 6) "0".repeat(6 - digits.length) + digits else digits
        return "No. " + padded
    }

    /** A number is only a number if it could have been minted. */
    fun valid(number: Int): Boolean = number >= FIRST
}
