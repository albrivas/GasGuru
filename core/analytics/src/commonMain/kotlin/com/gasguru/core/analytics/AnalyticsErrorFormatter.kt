package com.gasguru.core.analytics

private const val MAX_ERROR_MESSAGE_LENGTH = 150
private const val URL_PLACEHOLDER = "<url>"
private val urlRegex = Regex(pattern = """https?://\S+""")

// Only the first line is kept: network exceptions append request headers and bodies after it.
fun Throwable.toAnalyticsErrorMessage(): String =
    message.orEmpty()
        .lineSequence()
        .first()
        .replace(regex = urlRegex, replacement = URL_PLACEHOLDER)
        .take(n = MAX_ERROR_MESSAGE_LENGTH)

fun Throwable.toAnalyticsErrorType(): String = this::class.simpleName.orEmpty()
