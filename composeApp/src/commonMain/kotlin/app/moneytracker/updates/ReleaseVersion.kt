package app.moneytracker.updates

/**
 * A MoneyTracker version as tagged on GitHub: "0.5.1", "0.5.1-beta3" (a "v" in front is allowed).
 * A version with a suffix is a beta and comes before the same version without one.
 */
data class ReleaseVersion(val numbers: List<Int>, val label: String = "", val labelNumber: Int = 0) : Comparable<ReleaseVersion> {
    val isBeta get() = label.isNotEmpty()

    /** How people read it: "0.5.1 beta 3". */
    fun display(): String = numbers.joinToString(".") + if (isBeta) " $label" + (if (labelNumber > 0) " $labelNumber" else "") else ""

    override fun compareTo(other: ReleaseVersion): Int {
        for (i in 0 until maxOf(numbers.size, other.numbers.size)) {
            val byNumber = numbers.getOrElse(i) { 0 }.compareTo(other.numbers.getOrElse(i) { 0 })
            if (byNumber != 0) return byNumber
        }
        return when {
            isBeta != other.isBeta -> if (isBeta) -1 else 1
            label != other.label -> label.compareTo(other.label)
            else -> labelNumber.compareTo(other.labelNumber)
        }
    }

    companion object {
        /** Until the first stable 1.0.0, betas are offered too; from then on, stable versions only. */
        val FIRST_STABLE = ReleaseVersion(listOf(1, 0, 0))

        /** Null when [text] isn't a version ("v0.5.1-beta3" and "0.5.1" are). */
        fun parse(text: String): ReleaseVersion? {
            val match = Regex("""^v?(\d+(?:\.\d+)*)(?:-([a-zA-Z]+)\.?(\d*))?$""").matchEntire(text.trim()) ?: return null
            val (numbers, label, labelNumber) = match.destructured
            return ReleaseVersion(numbers.split('.').map { it.toInt() }, label.lowercase(), labelNumber.toIntOrNull() ?: 0)
        }
    }
}

/** Whether someone on [installed] is offered betas: yes until they have the stable 1.0.0 or later. */
fun offersBetas(installed: ReleaseVersion): Boolean = installed < ReleaseVersion.FIRST_STABLE
