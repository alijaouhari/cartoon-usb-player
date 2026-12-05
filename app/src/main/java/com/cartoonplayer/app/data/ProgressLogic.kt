package com.cartoonplayer.app.data

/** Rules for resume position and watched status. Pure logic, unit tested. */
object ProgressRules {
    const val MIN_RESUME_MS = 5_000L

    fun isWatched(positionMs: Long, durationMs: Long): Boolean {
        if (durationMs <= 0) return false
        if (positionMs >= durationMs * 0.95) return true
        // Long episodes with credits: the last 20 seconds count as finished.
        return durationMs > 120_000 && durationMs - positionMs <= 20_000
    }

    fun build(
        episodeId: String,
        positionMs: Long,
        durationMs: Long,
        ended: Boolean,
        now: Long,
    ): ProgressEntity {
        val watched = ended || isWatched(positionMs, durationMs)
        val pos = when {
            watched -> 0L
            positionMs < MIN_RESUME_MS -> 0L
            else -> positionMs
        }
        return ProgressEntity(episodeId, pos, durationMs, watched, now)
    }

    fun resumePosition(p: ProgressEntity?): Long =
        if (p == null || p.watched || p.positionMs < MIN_RESUME_MS) 0L else p.positionMs

    fun fraction(p: ProgressEntity?): Float =
        if (p == null || p.watched || p.durationMs <= 0) 0f
        else (p.positionMs.toFloat() / p.durationMs).coerceIn(0f, 1f)
}

/** Decides which episode "Continue" should play for a show. */
object ContinueLogic {
    data class Pick(
        val episode: EpisodeEntity,
        val resume: Boolean,
        val fraction: Float,
        val hasHistory: Boolean,
        val allWatched: Boolean,
        val lastPlayed: Long,
    )

    /** [episodes] must be in playing order. */
    fun pick(episodes: List<EpisodeEntity>, progress: Map<String, ProgressEntity>): Pick? {
        if (episodes.isEmpty()) return null
        val last = episodes
            .mapNotNull { e -> progress[e.id]?.let { e to it } }
            .maxByOrNull { it.second.lastPlayed }
            ?: return Pick(episodes.first(), false, 0f, false, false, 0L)

        val (ep, p) = last
        if (!p.watched) {
            return Pick(
                ep,
                p.positionMs >= ProgressRules.MIN_RESUME_MS,
                ProgressRules.fraction(p),
                true,
                false,
                p.lastPlayed,
            )
        }
        val idx = episodes.indexOf(ep)
        val next = episodes.drop(idx + 1).firstOrNull { progress[it.id]?.watched != true }
            ?: episodes.firstOrNull { progress[it.id]?.watched != true }
        if (next == null) return Pick(episodes.first(), false, 0f, true, true, p.lastPlayed)
        val np = progress[next.id]
        return Pick(
            next,
            ProgressRules.resumePosition(np) > 0,
            ProgressRules.fraction(np),
            true,
            false,
            p.lastPlayed,
        )
    }
}
