package com.kusamaru.standroid

/** Timing and classification for multi-line comments and explicit comment-art layers. */
internal object CommentArt {
    private val durationCommand = Regex("^@([0-9]+(?:\\.[0-9]+)?)$")

    fun isArt(text: String, commands: String): Boolean =
        text.contains('\n') || commands.split(Regex("\\s+")).any { it.equals("ca", ignoreCase = true) }

    fun durationMs(commands: String, defaultMs: Long): Long {
        val seconds = commands.split(Regex("\\s+"))
            .asSequence().mapNotNull { durationCommand.matchEntire(it)?.groupValues?.get(1)?.toDoubleOrNull() }
            .firstOrNull() ?: return defaultMs
        return (seconds * 1000.0).toLong().coerceIn(1L, 60 * 60 * 1000L)
    }

    fun activeAt(positionMs: Long, startMs: Long, durationMs: Long): Boolean =
        positionMs >= startMs && positionMs - startMs < durationMs

    fun lines(text: String): List<String> = text.replace("\r\n", "\n").split('\n')

    fun key(fork: Int, number: String, userId: String, date: String, vpos: String, body: String): String =
        if (number.isNotBlank() && number != "-1") "$fork:$number" else "$fork:$userId:$date:$vpos:$body"
}
