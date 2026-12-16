package fail.terrible.dev.hermod.engine

/**
 * What waits across the conversations, as the engine counts it on every device of the account:
 * voice messages missed and messages not read. Read or heard on another device, it stops waiting
 * here too.
 */
object Waiting {
    /** How many voice messages and messages wait, in all. */
    fun total(missed: Map<Target, Int>, unread: Map<Target, Int>): Int =
        missed.values.sumOf { it.coerceAtLeast(0) } + unread.values.sumOf { it.coerceAtLeast(0) }

    /**
     * Whether the message notifications go: something waited, and nothing does now, wherever it
     * was read or heard. A count that only falls keeps them; one that was already nothing changes
     * nothing, so a notification for a nudge or a request is not taken away by itself.
     */
    fun cleared(before: Int, after: Int): Boolean = before > 0 && after == 0
}
