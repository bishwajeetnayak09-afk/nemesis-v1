package com.example

import com.example.game.ArenaEngine
import com.example.game.ArenaEventListener
import com.example.model.AttackPatternType
import com.example.model.BuiltInBossPresets
import com.example.model.MatchTelemetry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArenaEngineTest {

    @Test
    fun builtInPresets_coverAllFourAttackPatternsAndValidStats() {
        assertEquals(3, BuiltInBossPresets.presets.size)
        val coveredPatterns = mutableSetOf<AttackPatternType>()

        for (preset in BuiltInBossPresets.presets) {
            assertTrue(preset.name.isNotBlank())
            assertTrue(preset.maxHp >= 900)
            assertEquals(2, preset.attackPhases.size)
            preset.attackPhases.forEach { phase -> coveredPatterns.addAll(phase.patterns) }
        }

        assertEquals(AttackPatternType.entries.toSet(), coveredPatterns)
    }

    @Test
    fun arenaEngine_dashCooldownTelemetryAndVictoryFlow() {
        var dashCount = 0
        var phaseTransitions = 0
        var finishedTelemetry: MatchTelemetry? = null

        val testBoss = BuiltInBossPresets.presets.first().copy(maxHp = 120)
        val engine = ArenaEngine(
            blueprint = testBoss,
            listener = object : ArenaEventListener {
                override fun onPlayerDash() {
                    dashCount++
                }

                override fun onPlayerHit() = Unit

                override fun onPhaseTransition(newPhase: Int, title: String) {
                    phaseTransitions++
                }

                override fun onMatchFinished(telemetry: MatchTelemetry) {
                    finishedTelemetry = telemetry
                }
            }
        )

        engine.updateArenaBounds(
            widthUnits = 1000f,
            heightUnits = 1800f,
            topMarginUnits = 180f,
            bottomMarginUnits = 180f
        )

        // Left dash increments leftDashes and sets 1.5s cooldown
        engine.moveInputX = -1f
        engine.moveInputY = 0f
        engine.triggerDash()
        assertEquals(1, dashCount)
        assertTrue(engine.dashCooldown > 1.4f)
        assertTrue(engine.iFramesTimer > 0.2f)

        // Second dash during cooldown is ignored
        engine.triggerDash()
        assertEquals(1, dashCount)

        // Fire continuously until boss HP drops to 0
        engine.moveInputX = 0f
        engine.isFiring = true
        repeat(400) {
            if (!engine.isFinished) {
                engine.step(0.016f)
            }
        }

        val result = finishedTelemetry
        assertNotNull(result)
        assertTrue(result!!.victory)
        assertEquals(1, result.leftDashes)
        assertEquals(0, result.rightDashes)
        assertTrue(result.totalShotsFired > 0)
        assertTrue(result.shotsHit > 0)
        assertTrue(phaseTransitions >= 1)
        assertTrue(result.toAiPromptSummary().contains("dashed left 1 times"))
    }
}
