package app.workshopmanager.update

/** Compares release versions such as `v0.2.0` with the version of the running build. */
object AppVersion {
    /**
     * Numeric dot-separated parts of [version]; a leading `v` and suffixes such as `-beta` or `+build`
     * are ignored. Returns null when there is no numeric version to compare.
     */
    fun parts(version: String): List<Int>? {
        val core = version.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-').substringBefore('+')
        if (core.isEmpty()) return null
        val parts = core.split('.').map { segment ->
            val digits = segment.takeWhile(Char::isDigit)
            if (digits.isEmpty() || digits.length != segment.length) return null
            digits.toIntOrNull() ?: return null
        }
        return parts
    }

    /** True when [candidate] is strictly newer than [current]; missing trailing parts count as zero. */
    fun isNewer(candidate: String, current: String): Boolean {
        val newer = parts(candidate) ?: return false
        val older = parts(current) ?: return false
        for (i in 0 until maxOf(newer.size, older.size)) {
            val a = newer.getOrElse(i) { 0 }
            val b = older.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }
}
