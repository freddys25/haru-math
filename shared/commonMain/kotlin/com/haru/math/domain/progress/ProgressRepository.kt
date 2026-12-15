package com.haru.math.domain.progress

interface ProgressRepository {
    fun completed(): Set<String>
    fun isComplete(nodeId: String): Boolean
    fun markComplete(nodeId: String)
    fun reset()
    fun replaceAll(nodeIds: Collection<String>) {
        reset()
        nodeIds.forEach(::markComplete)
    }
}

class InMemoryProgressRepository : ProgressRepository {
    private val completedNodes = linkedSetOf<String>()

    override fun completed(): Set<String> = completedNodes.toSet()

    override fun isComplete(nodeId: String): Boolean = nodeId in completedNodes

    override fun markComplete(nodeId: String) {
        completedNodes.add(nodeId)
    }

    override fun reset() = completedNodes.clear()
}
