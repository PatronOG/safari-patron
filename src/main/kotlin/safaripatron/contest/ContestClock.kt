package safaripatron.contest

/** Mirror the visible timer. Keep the last clock correction when switching islands or between contests. */
internal class ContestClock {
    companion object {
        const val PERIOD = 1200
        const val ACTIVE = PERIOD - 30
        private const val FIRST_START = 15 * 60
        val header = Regex("""^miria['’]s contest(?=\s|:|$)""", RegexOption.IGNORE_CASE)
        private val timer = Regex("""(?:([0-9]{1,2})m(?:\s*([0-9]{1,2})s)?|([0-9]{1,2})s)$""", RegexOption.IGNORE_CASE)

        fun read(lines: List<String>): Int? {
            val line = lines.firstOrNull { it.startsWith("Miria", ignoreCase = true) && header.containsMatchIn(it) } ?: return null
            val match = timer.matchEntire(header.replaceFirst(line, "").trimStart(' ', ':')) ?: return null
            val minutes = match.groups[1]?.value?.toInt() ?: 0
            val seconds = (match.groups[2] ?: match.groups[3])?.value?.toInt() ?: 0
            return (minutes * 60 + seconds).takeIf { seconds < 60 && it <= ACTIVE }
        }
    }

    private var correctionMs = 0L
    private var previous: Int? = null
    var window = -1L
        private set
    var elapsed = 0
        private set
    val remaining get() = (ACTIVE - elapsed).coerceAtLeast(0)
    val nextStart get() = PERIOD - elapsed

    fun update(nowMs: Long, observed: Int?) {
        val local = nowMs - FIRST_START * 1000L
        val periodMs = PERIOD * 1000L
        if (observed != null && observed != previous) {
            // Anchor once per displayed second so a repeated 0s cannot hold the break at 0:30.
            val offset = (ACTIVE - observed) * 1000L - Math.floorMod(local, periodMs)
            correctionMs = Math.floorMod(offset + periodMs / 2, periodMs) - periodMs / 2
        }
        previous = observed
        val synced = local + correctionMs
        window = Math.floorDiv(synced, periodMs)
        elapsed = if (observed != null && observed > 0) ACTIVE - observed
            else (Math.floorMod(synced, periodMs) / 1000L).toInt()
    }
}
