package com.opensolr.keys

class ClipboardHistory {

    data class Entry(
        val text: String,
        val createdAt: Long,
        val pinned: Boolean = false
    )

    private val entries = mutableListOf<Entry>()

    companion object {
        const val MAX_RECENT = 30
        const val MAX_PINNED = 30
        const val MAX_BYTES = 10 * 1024
        const val EXPIRY_MS = 60 * 60 * 1000L
    }

    @Synchronized
    fun add(text: String, sensitive: Boolean = false) {
        if (sensitive || text.isBlank()) return
        if (text.toByteArray(Charsets.UTF_8).size > MAX_BYTES) return

        cleanup()

        if (entries.any { it.text == text && it.pinned }) return

        entries.removeAll { it.text == text }

        entries.add(
            0,
            Entry(text, System.currentTimeMillis())
        )

        trim()
    }

    @Synchronized
    fun list(): List<Entry> {
        cleanup()
        return entries.toList()
    }

    @Synchronized
    fun pin(text: String) {
        cleanup()

        if (entries.count { it.pinned } >= MAX_PINN) return

        val index = entries.indexOfFirst { it.text == text }
        if (index < 0) return

        entries[index] = entries[index].copy(pinned = true)
    }

    @Synchronized
    fun unpin(text: String) {
        val index = entries.indexOfFirst { it.text == text }
        if (index < 0) return

        entries[index] = entries[index].copy(
            pinned = false,
            createdAt = System.currentTimeMillis()
        )

        trim()
    }

    @Synchronized
    fun delete(text: String) {
        entries.removeAll { it.text == text }
    }

    @Synchronized
    fun clearRecent() {
        entries.removeAll { !it.pinned }
    }

    @Synchronized
    fun clearAll() {
        entries.clear()
    }

    private fun cleanup() {
        val now = System.currentTimeMillis()

        entries.removeAll {
            !it.pinned &&
            (now < it.createdAt || now - it.createdAt >= EXPIRY_MS)
        }
    }

    private fun trim() {
        var recentCount = entries.count { !it.pinned }

        val iterator = entries.listIterator(entries.size)

        while (iterator.hasPrevious() && recentCount > MAX_RECENT) {
            if (!iterator.previous().pinned) {
                iterator.remove()
                recentCount--
            }
        }
    }
}
