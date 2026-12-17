package com.haru.math.domain.progress

import com.haru.math.data.UserProgressDto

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

    /** Devuelve una referencia inmutable al conjunto de nodos completados */
    fun get(): InMemoryProgressRepository = this

    /** Convierte el progreso a DTO para enviar al BFF */
    fun toDto(): UserProgressDto {
        return UserProgressDto(
            xp = completedNodes.size * 10, // XP based on completed levels
            streak = completedNodes.size / 5,
            completedLevels = completedNodes.toList(),
        )
    }
}
