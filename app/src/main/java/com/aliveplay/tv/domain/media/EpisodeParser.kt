package com.aliveplay.tv.domain.media

data class EpisodeInfo(val show: String, val season: Int, val episode: Int)

/**
 * Reads show / season / episode from common file-name patterns (S01E02, 1x02).
 * File names are only a hint: the result is used to order "next episode", never as proof.
 */
object EpisodeParser {
    private val sxe = Regex("(?i)^(.*?)[ ._-]*s(\\d{1,2})[ ._-]?e(\\d{1,3})")
    private val nxn = Regex("(?i)^(.*?)[ ._-]*\\b(\\d{1,2})x(\\d{2,3})\\b")

    fun parse(fileName: String): EpisodeInfo? {
        val base = fileName.substringBeforeLast('.')
        val m = sxe.find(base) ?: nxn.find(base) ?: return null
        val show = m.groupValues[1].replace('.', ' ').replace('_', ' ').trim().lowercase()
        return EpisodeInfo(show, m.groupValues[2].toInt(), m.groupValues[3].toInt())
    }
}
