package com.haru.math.domain.math

import com.haru.math.domain.curriculum.LevelSpec
import com.haru.math.domain.curriculum.NodeType
import com.haru.math.domain.curriculum.Operation
import com.haru.math.domain.curriculum.PhysicalToolHint
import com.haru.math.domain.curriculum.ScaffoldLevel
import com.haru.math.domain.curriculum.VisualAidType
import kotlin.test.Test
import kotlin.test.assertEquals

class ExerciseGeneratorTest {

    private val generator = ExerciseGenerator()

    private fun spec(levelNumber: Int): LevelSpec = LevelSpec(
        levelNumber = levelNumber,
        unitId = (levelNumber - 1) / 10 + 1,
        nodeType = NodeType.LESSON,
        title = "Nivel $levelNumber",
        pedagogicalGoal = "Meta del nivel $levelNumber",
        scaffoldLevel = ScaffoldLevel.FULL_TRACE,
        exercisesRequired = 5,
        visualAidType = VisualAidType.COUNTING_OBJECTS,
        physicalToolHint = PhysicalToolHint.USE_FINGERS,
        operation = Operation.ADD,
    )

    @Test
    fun same_seed_produces_same_exercise() {
        for (level in 1..50) {
            val first = generator.generate(spec(level), attempt = 0)
            val second = generator.generate(spec(level), attempt = 0)
            assertEquals(first.expectedResult, second.expectedResult, "Nivel $level")
            assertEquals(first.id, second.id, "Nivel $level")
        }
    }

    @Test
    fun different_attempts_produce_valid_exercises() {
        for (level in 1..50) {
            for (attempt in 0..2) {
                val exercise = generator.generate(spec(level), attempt)
                assertEquals(spec(level).levelId, exercise.levelId, "Nivel $level intento $attempt")
            }
        }
    }
}
