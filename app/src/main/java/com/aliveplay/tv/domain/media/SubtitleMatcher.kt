package com.aliveplay.tv.domain.media

/**
 * Decides whether a subtitle file belongs to a video.
 * Accepts "Movie.srt", "Movie.en.srt", "Movie.hi.forced.srt"; rejects "Movie 2.srt", "Movie.2010.srt".
 */
object SubtitleMatcher {
    private val tags = setOf("forced", "sdh", "cc", "default")

    fun matches(videoName: String, subName: String): Boolean {
        val vBase = videoName.substringBeforeLast('.')
        val sBase = subName.substringBeforeLast('.')
        if (sBase.equals(vBase, ignoreCase = true)) return true
        if (sBase.length <= vBase.length || !sBase.startsWith(vBase, ignoreCase = true)) return false
        val rest = sBase.substring(vBase.length)
        if (rest[0] != '.' && rest[0] != '_' && rest[0] != '-' && rest[0] != ' ') return false
        val tokens = rest.split('.', '_', '-', ' ').filter { it.isNotEmpty() }
        return tokens.isNotEmpty() && tokens.size <= 3 && tokens.all { isLanguageOrTag(it) }
    }

    private fun isLanguageOrTag(t: String) =
        t.lowercase() in tags || (t.length in 2..3 && t.all { it.isLetter() })
}
