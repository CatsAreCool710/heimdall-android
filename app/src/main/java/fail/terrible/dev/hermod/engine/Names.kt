// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.engine

/**
 * Names and addresses as the engine and the server compare them, through hermod-mobile, so a
 * form refuses a name before anything is sent and a lookup finds what someone typed.
 */
object Names {
    /** Why a server would refuse a name for an account or, with [channel], a channel. */
    enum class Problem { LEADING_DASH, RESERVED }

    /**
     * What is wrong with [name], or null. [reserved] is hermod-proto's `reserved_name`, which a
     * test may stand in for.
     */
    fun problem(
        name: String,
        channel: Boolean,
        reserved: (String, Boolean) -> Boolean = { n, c -> uniffi.hermod_mobile.reservedName(n, c) },
    ): Problem? {
        val typed = name.trim()
        return when {
            typed.isEmpty() -> null
            typed.startsWith('-') -> Problem.LEADING_DASH
            reserved(typed, channel) -> Problem.RESERVED
            else -> null
        }
    }

    /** The name in an address someone typed for a new account: before the `@`, if there is one. */
    fun accountName(address: String): String = address.trim().substringBefore('@')

    /** Whether two addresses are one account: names in any letter case, domains ignoring case. */
    fun sameAddress(a: String, b: String): Boolean = uniffi.hermod_mobile.sameAddress(a, b)
}
