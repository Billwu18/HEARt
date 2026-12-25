package com.tingke.listening.data

/**
 * A device-model group for the Today / calendar record lists.
 *
 * Sessions with a captured [ListeningSession.deviceName] are grouped by that product name
 * (the model). Sessions from before the optional name capture (or when it was off) have no
 * name; those are grouped by their coarse [HeadphoneKind] so they do not vanish or get
 * mis-attributed to a named model. The group total is the same effective software estimate
 * used by the row (countedMs - correctedMs, floored at 0), never an experimental estimate.
 */
data class DeviceSessionGroup(
    val key: String,
    /** Product name when captured; otherwise the coarse kind label (e.g. “蓝牙耳机”). */
    val title: String,
    val kindLabel: String,
    /** True when [title] is a captured product name rather than a coarse kind label. */
    val named: Boolean,
    val sessions: List<ListeningSession>,
    /** Sum of each session's effective software time; includes the open session's current time. */
    val effectiveMs: Long,
    /** True when one of the sessions is still counting. */
    val hasOpenSession: Boolean,
) {
    val count: Int get() = sessions.size
}

object SessionGrouping {

    /**
     * @param newestFirst Today passes true so the freshest listening session (and the group
     * containing it) is on top; the calendar keeps the default chronological (oldest-first)
     * order it has always used.
     */
    fun group(sessions: List<ListeningSession>, newestFirst: Boolean = false): List<DeviceSessionGroup> {
        if (sessions.isEmpty()) return emptyList()
        val ordered = if (newestFirst) {
            sessions.sortedByDescending { it.startMs }
        } else {
            sessions.sortedBy { it.startMs }
        }
        val buckets = LinkedHashMap<String, MutableList<ListeningSession>>()
        for (session in ordered) {
            val name = session.deviceName?.trim()?.takeIf { it.isNotEmpty() }
            val key = if (name != null) "name:$name" else "kind:${session.kind.storage}"
            buckets.getOrPut(key) { mutableListOf() }.add(session)
        }
        val groups = buckets.map { (key, list) ->
            val sorted = if (newestFirst) list.sortedByDescending { it.startMs } else list.sortedBy { it.startMs }
            val first = sorted.first()
            val name = first.deviceName?.trim()?.takeIf { it.isNotEmpty() }
            DeviceSessionGroup(
                key = key,
                title = name ?: first.kind.label,
                kindLabel = first.kind.label,
                named = name != null,
                sessions = sorted,
                effectiveMs = sorted.sumOf { it.effectiveMs },
                hasOpenSession = sorted.any { it.isOpen },
            )
        }
        return if (newestFirst) {
            groups.sortedByDescending { group -> group.sessions.maxOf { it.startMs } }
        } else {
            groups.sortedBy { group -> group.sessions.minOf { it.startMs } }
        }
    }
}
