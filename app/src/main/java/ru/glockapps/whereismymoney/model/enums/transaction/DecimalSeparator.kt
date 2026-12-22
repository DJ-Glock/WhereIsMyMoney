package ru.glockapps.whereismymoney.model.enums.transaction

/** How a bank writes cents. [AUTO] takes three digits after a dot or comma for thousands, and one or two digits for cents. */
enum class DecimalSeparator { AUTO, DOT, COMMA }
