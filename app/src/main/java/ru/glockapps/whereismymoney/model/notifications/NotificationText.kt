package ru.glockapps.whereismymoney.model.notifications

// Format characters (zero-width, bidi marks, BOM), controls other than line breaks and tabs, and variation selectors.
private val invisible = Regex("""[\p{Cf}\u0000-\u0008\u000E-\u001F\u007F-\u0084\u0086-\u009F\u034F\uFE00-\uFE0F]+""")
private val whitespace = Regex("""[\s\p{Z}\u000B\u0085]+""")

/** Drop invisible characters and turn line breaks and any other whitespace into single spaces. */
internal fun String.normalizedNotificationText(): String = whitespace.replace(invisible.replace(this, ""), " ").trim()

/** Only expense rules interpret | as OR. A blank option must never match every message. */
internal fun String.ruleAlternatives(): Sequence<String> =
    splitToSequence('|').map { it.normalizedNotificationText() }.filter { it.isNotEmpty() }
