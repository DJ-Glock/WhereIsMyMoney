package ru.glockapps.whereismymoney.model.notifications

/**
 * One bank message found in a notification. [order] is the position of the matching channel, [lineEnds] are the ends of its inner lines.
 * [fullText] also has the lines that [cutTo] has removed from [text].
 */
internal class RecognizedMessage(
    val text: String,
    val parser: BankNotificationParser,
    val order: Int,
    val parsed: ParsedBankTransaction,
    private val lineEnds: List<Int>,
    val fullText: String = text,
) {
    /** The message without its last lines, starting with the longest. An app can add unrelated lines below a message. */
    val beginnings: List<String> get() = lineEnds.asReversed().map { text.take(it).trim() }

    fun cutTo(beginning: String) = RecognizedMessage(beginning, parser, order, parsed, lineEnds.filter { it < beginning.length }, fullText)
}

private const val MAX_MESSAGES = 20
private val lineBreaks = Regex("""[\n\r\u000B\u000C\u0085\u2028\u2029]+""")

/**
 * Find every payment in a text that may join several bank messages. A new message starts only where the fixed
 * beginning of a channel pattern occurs again, so a line break or a balance inside one message does not split it.
 */
internal fun List<BankNotificationParser>.recognize(raw: String): List<RecognizedMessage> {
    val lines = raw.split(lineBreaks).map { it.normalizedNotificationText() }.filter { it.isNotEmpty() }
    if (lines.isEmpty()) return emptyList()
    val text = lines.joinToString(" ")
    val lineStarts = lines.runningFold(0) { offset, line -> offset + line.length + 1 }.toSet()
    val starts = (mapNotNull { it.head }.distinct().flatMap { text.messageStarts(it) } + 0).distinct().sorted().take(MAX_MESSAGES)
    val ends = starts.drop(1) + text.length

    // Choose the split with the most payments. Equal splits prefer longer messages.
    val best = HashMap<Int, List<RecognizedMessage>?>()
    best[text.length] = emptyList()
    for (start in starts.asReversed()) {
        var choice: List<RecognizedMessage>? = null
        for (end in ends.asReversed()) {
            if (end <= start) break
            val rest = best[end] ?: continue
            val lineEnds = lineStarts.filter { it in start + 1 until end }.map { it - start }
            val message = recognizeOne(text.substring(start, end).trim(), lineEnds)
            val option = when {
                message != null -> listOf(message) + rest
                // Only whole lines can be skipped as unrelated messages.
                start in lineStarts && (end == text.length || end in lineStarts) -> rest
                else -> continue
            }
            if (choice == null || option.size > choice.size) choice = option
        }
        best[start] = choice
    }
    return best[0].orEmpty()
}

private fun List<BankNotificationParser>.recognizeOne(text: String, lineEnds: List<Int>): RecognizedMessage? {
    for ((order, parser) in withIndex()) {
        val parsed = parser.parse(text) ?: continue
        return RecognizedMessage(text, parser, order, parsed, lineEnds)
    }
    return null
}

private fun String.messageStarts(head: String): List<Int> =
    generateSequence(indexOf(head)) { indexOf(head, it + 1) }.takeWhile { it >= 0 }.filter { it == 0 || this[it - 1] == ' ' }.toList()
