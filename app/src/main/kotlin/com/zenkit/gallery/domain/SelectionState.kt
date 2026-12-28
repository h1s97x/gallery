package com.zenkit.gallery.domain

/** 网格多选状态。取消最后一项后自动退出多选模式。 */
data class SelectionState(
    val active: Boolean = false,
    val selected: Set<Long> = emptySet(),
) {
    val count: Int get() = selected.size
    val isEmpty: Boolean get() = selected.isEmpty()

    fun isSelected(id: Long): Boolean = id in selected

    fun toggle(id: Long): SelectionState {
        val next = if (id in selected) selected - id else selected + id
        return if (next.isEmpty()) SelectionState() else SelectionState(active = true, selected = next)
    }

    fun selectAll(ids: Collection<Long>): SelectionState {
        val next = ids.toSet()
        return if (next.isEmpty()) SelectionState() else SelectionState(active = true, selected = next)
    }

    fun remove(ids: Set<Long>): SelectionState {
        val next = selected - ids
        return if (next.isEmpty()) SelectionState() else copy(selected = next)
    }

    fun clear(): SelectionState = SelectionState()

    companion object {
        fun start(id: Long): SelectionState = SelectionState(active = true, selected = setOf(id))
    }
}
