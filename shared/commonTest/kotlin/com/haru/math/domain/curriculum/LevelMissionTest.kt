package com.haru.math.domain.curriculum

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Certificacion del registro de misiones escalable a los 50 niveles. */
class LevelMissionTest {

    @Test
    fun `registry resolves every level from one to fifty`() {
        val resolved = (1..50).map { LevelMission.forLevel(it) }

        assertEquals(50, resolved.size)
        assertTrue(resolved.all { it.id.isNotBlank() && it.description.isNotBlank() })
        assertTrue(resolved.all { it.id == "NONE" || it.id in setOf("N1", "N2") })
    }

    @Test
    fun `N1 covers counting levels and N2 covers balance levels`() {
        assertEquals(LevelMission.N1, LevelMission.forLevel(1))
        assertEquals(LevelMission.N1.copy(steps = LevelMission.n1Steps(8)), LevelMission.forLevel(8))
        assertEquals(LevelMission.NONE, LevelMission.forLevel(9))
        assertEquals(LevelMission.N2, LevelMission.forLevel(11))
        assertEquals(LevelMission.N2.copy(steps = LevelMission.n2Steps(8)), LevelMission.forLevel(18))
        assertEquals(LevelMission.NONE, LevelMission.forLevel(19))
        assertEquals(LevelMission.NONE, LevelMission.forLevel(50))
    }

    @Test
    fun `mission lookup and board type parsing are case insensitive`() {
        assertEquals(MissionBoardType.OBJECTS_COUNT, LevelMission.forId("n1").boardType)
        assertEquals(MissionBoardType.BALANCE_SCALE, LevelMission.forId(" N2 ").boardType)
        assertEquals(MissionBoardType.NONE, LevelMission.forId("desconocida").boardType)
        assertEquals(MissionBoardType.OBJECTS_COUNT, MissionBoardType.fromWire("objects_count"))
        assertEquals(MissionBoardType.NONE, MissionBoardType.fromWire(null))
        assertEquals(3, LevelMission.all.size)
    }

    @Test
    fun `only real missions have an active board`() {
        assertTrue(LevelMission.N1.boardType.isMission)
        assertTrue(LevelMission.N2.boardType.isMission)
        assertFalse(LevelMission.NONE.boardType.isMission)
        assertFalse(LevelMission.forLevel(50).boardType.isMission)
    }
}
