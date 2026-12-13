package com.example

import com.example.game.ai.FairAiController
import com.example.game.core.AiDifficulty
import com.example.game.core.ArmorClass
import com.example.game.core.BalanceData
import com.example.game.core.BuildingType
import com.example.game.core.MapLayout
import com.example.game.core.MatchConfig
import com.example.game.core.UnitType
import com.example.game.core.VictoryCondition
import com.example.game.core.WeaponClass
import com.example.game.missions.ChallengeCatalog
import com.example.game.persistence.SaveLoadResult
import com.example.game.persistence.SaveManager
import com.example.game.simulation.PlacementResult
import com.example.game.simulation.SimulationEngine
import com.example.game.world.MapGenerator
import com.example.game.world.MatchFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.io.path.createTempDirectory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrivateCommandSimulationTest {

    @Test
    fun `all 17 units and 5 defensive structures are defined in BalanceData`() {
        assertEquals(17, UnitType.entries.size)
        assertEquals(17, BalanceData.units.size)
        val defenses = BalanceData.buildings.values.filter { it.isDefense }
        assertEquals(5, defenses.size)
        assertEquals(12, ChallengeCatalog.allChallenges.size)
    }

    @Test
    fun `counter damage matrix follows rock paper scissors rules`() {
        val aaVsAir = BalanceData.calculateDamage(50f, WeaponClass.ANTI_AIR, 4f, ArmorClass.AIRCRAFT)
        val aaVsHeavy = BalanceData.calculateDamage(50f, WeaponClass.ANTI_AIR, 14f, ArmorClass.HEAVY)
        assertTrue("Anti-Air should deal much more damage to aircraft than heavy armor", aaVsAir > aaVsHeavy * 2.5f)

        val artyVsStructure = BalanceData.calculateDamage(80f, WeaponClass.ARTILLERY_SHELL, 12f, ArmorClass.STRUCTURE)
        val cannonVsStructure = BalanceData.calculateDamage(80f, WeaponClass.CANNON, 12f, ArmorClass.STRUCTURE)
        assertTrue("Artillery should outperform standard cannon against structures", artyVsStructure > cannonVsStructure * 1.5f)

        val airVsHeavy = BalanceData.calculateDamage(100f, WeaponClass.AIR_STRIKE, 14f, ArmorClass.HEAVY)
        val cannonVsHeavy = BalanceData.calculateDamage(100f, WeaponClass.CANNON, 14f, ArmorClass.HEAVY)
        assertTrue("Air strike should punish heavy armor much harder than light cannons", airVsHeavy > cannonVsHeavy * 1.8f)
    }

    @Test
    fun `deterministic map generation reproduces identical maps for same seed`() {
        for (layout in MapLayout.entries) {
            val mapA = MapGenerator.generate(layout, seed = 987654L)
            val mapB = MapGenerator.generate(layout, seed = 987654L)
            assertTrue(mapA.terrain.contentEquals(mapB.terrain))
            assertEquals(mapA.resourceNodes.size, mapB.resourceNodes.size)
            assertTrue("Map must contain at least one rare ore deposit", mapA.resourceNodes.any { it.isRareOre })
        }
    }

    @Test
    fun `HQ passive recovery income works even with zero credits and no extractors`() {
        val engine = MatchFactory.createSkirmish(MatchConfig(startingCredits = 0))
        engine.world.buildings.removeAll { it.factionId == 0 && it.type == BuildingType.EXTRACTOR }
        engine.recalculateFactionMetrics()

        repeat(40) { engine.stepFixed() } // 2 seconds
        val credits = engine.world.faction(0)!!.credits
        assertTrue("HQ recovery trickle must generate credits when extractors are gone", credits > 10f)
    }

    @Test
    fun `power shortage reduces factory and defense efficiency`() {
        val engine = MatchFactory.createSkirmish(MatchConfig(startingCredits = 5000))
        val hq = engine.world.buildings.first { it.factionId == 0 && it.type == BuildingType.HQ }
        // Place Tier 1 power-draining structures on open ground north of HQ without extra generators
        assertNotNull(engine.placeBuilding(0, BuildingType.LAND_FACTORY, hq.x, hq.y - 120f, instant = true))
        assertNotNull(engine.placeBuilding(0, BuildingType.GUN_TURRET, hq.x + 96f, hq.y - 120f, instant = true))
        assertNotNull(engine.placeBuilding(0, BuildingType.GUN_TURRET, hq.x - 96f, hq.y - 120f, instant = true))
        engine.recalculateFactionMetrics()

        val f = engine.world.faction(0)!!
        assertTrue("Power consumed should exceed generated", f.powerConsumed > f.powerGenerated)
        assertTrue("Power efficiency should drop below 1.0 under shortage", f.powerEfficiency < 1.0f)
        assertTrue("Efficiency should not drop below configured floor", f.powerEfficiency >= BalanceData.LOW_POWER_EFFICIENCY_FLOOR)
    }

    @Test
    fun `anti turret spam blocks excessive local defenses`() {
        val engine = MatchFactory.createSkirmish(MatchConfig(startingCredits = 10000))
        val hq = engine.world.buildings.first { it.factionId == 0 && it.type == BuildingType.HQ }
        var placed = 0
        for (i in 0 until 10) {
            val res = engine.placeBuilding(0, BuildingType.GUN_TURRET, hq.x - 64f + (i % 4) * 40f, hq.y - 110f - (i / 4) * 40f, instant = true)
            if (res != null) placed++
        }
        assertTrue("Sector defense cap must prevent placing more than ${BalanceData.MAX_DEFENSES_PER_BUILDER_ZONE} turrets locally", placed <= BalanceData.MAX_DEFENSES_PER_BUILDER_ZONE)
    }

    @Test
    fun `production queue, cancellation refund, factory upgrade, and colossus rare ore gating`() {
        val engine = MatchFactory.createSkirmish(MatchConfig(startingCredits = 6000))
        val hq = engine.world.buildings.first { it.factionId == 0 && it.type == BuildingType.HQ }
        val factory = engine.placeBuilding(0, BuildingType.LAND_FACTORY, hq.x, hq.y - 120f, instant = true)
        assertNotNull(factory)

        // Queue & cancel Light Tank -> verify 80% refund
        val beforeCredits = engine.world.faction(0)!!.credits
        assertTrue(engine.queueUnitProduction(factory!!.id, UnitType.LIGHT_TANK))
        assertEquals(1, factory.productionQueue.size)
        assertTrue(engine.cancelQueuedUnit(factory.id, 0))
        val afterCancel = engine.world.faction(0)!!.credits
        val expectedLoss = BalanceData.unitDef(UnitType.LIGHT_TANK).creditCost * (1f - BalanceData.CANCEL_REFUND_RATIO)
        assertEquals(beforeCredits - expectedLoss, afterCancel, 2f)

        // Upgrade factory T1 -> T2 -> T3
        assertTrue(engine.startFactoryUpgrade(factory.id))
        repeat(400) { engine.stepFixed() }
        assertEquals(2, factory.tier)
        assertTrue(engine.startFactoryUpgrade(factory.id))
        repeat(500) { engine.stepFixed() }
        assertEquals(3, factory.tier)

        // Colossus must fail without Rare-Ore Mine
        assertFalse(engine.queueUnitProduction(factory.id, UnitType.COLOSSUS_WALKER))

        // Place Rare-Ore Mine -> Colossus succeeds (and max 1 enforced)
        val rareNode = engine.world.map.resourceNodes.first { it.isRareOre }
        assertNotNull(engine.placeBuilding(0, BuildingType.RARE_ORE_MINE, rareNode.worldX, rareNode.worldY, instant = true))
        engine.recalculateFactionMetrics()
        assertTrue(engine.queueUnitProduction(factory.id, UnitType.COLOSSUS_WALKER))
        assertFalse("Second Colossus must be blocked by maxPerFaction = 1", engine.queueUnitProduction(factory.id, UnitType.COLOSSUS_WALKER))
    }

    @Test
    fun `two unit types fight to destruction and pause freezes simulation`() {
        val engine = MatchFactory.createSkirmish(MatchConfig(startingCredits = 1000))
        val world = engine.world
        world.units.clear()

        val tank = MatchFactory.spawnUnitDirect(world, 0, UnitType.HEAVY_TANK, 500f, 500f)
        val buggy = MatchFactory.spawnUnitDirect(world, 1, UnitType.SCOUT_BUGGY, 570f, 500f)

        // Verify pause freezes simulation genuinely
        world.isPaused = true
        val startTick = world.tickCount
        repeat(20) { engine.stepFixed() }
        assertEquals(startTick, world.tickCount)

        // Unpause and simulate battle
        world.isPaused = false
        repeat(200) { engine.stepFixed() }
        assertTrue("Heavy Tank must survive against a single Scout Buggy", tank.isAlive)
        assertFalse("Scout Buggy must be destroyed by Heavy Tank", buggy.isAlive)
    }

    @Test
    fun `assassination victory triggers when enemy HQ is destroyed`() {
        val engine = MatchFactory.createSkirmish(MatchConfig(victoryCondition = VictoryCondition.ASSASSINATION))
        val enemyHq = engine.world.buildings.first { it.factionId == 1 && it.type == BuildingType.HQ }
        enemyHq.hp = 0f
        engine.stepFixed()
        assertEquals(0, engine.world.winnerFactionId)
    }

    @Test
    fun `fair AI builds base and spends real credits without cheating`() {
        val engine = MatchFactory.createSkirmish(MatchConfig(startingCredits = 1500, aiDifficulty = AiDifficulty.HARD))
        val ai = FairAiController(factionId = 1, difficulty = AiDifficulty.HARD, seed = 42L)
        val aiFaction = engine.world.faction(1)!!

        repeat(600) { // 30 seconds of simulated gameplay
            engine.stepFixed()
            ai.update(engine, SimulationEngine.FIXED_DT)
        }
        assertTrue("Fair AI should have spent credits on buildings or units", aiFaction.stats.creditsSpent > 0)
        assertTrue("AI credits must never go negative", aiFaction.credits >= 0f)
    }

    @Test
    fun `save and load preserves match state and rejects corrupted saves`() {
        val tmpDir = createTempDirectory("pc_saves_test").toFile()
        val manager = SaveManager(tmpDir)
        val engine = MatchFactory.createSkirmish(MatchConfig(mapLayout = MapLayout.CHOKE_POINT, mapSeed = 5555L, startingCredits = 1750))
        repeat(40) { engine.stepFixed() }

        assertTrue(manager.saveWorld("slot_1", "Test Save", engine.world))
        val loaded = manager.loadWorld("slot_1")
        assertTrue("Save must load cleanly", loaded is SaveLoadResult.Success)
        val restored = (loaded as SaveLoadResult.Success).engine.world
        assertEquals(MapLayout.CHOKE_POINT, restored.config.mapLayout)
        assertEquals(5555L, restored.config.mapSeed)
        assertEquals(engine.world.tickCount, restored.tickCount)
        assertEquals(engine.world.units.size, restored.units.size)

        // Write corrupted save and verify safe handling
        File(tmpDir, "slot_corrupt.json").writeText("{ broken json !!!")
        val corruptResult = manager.loadWorld("slot_corrupt")
        assertTrue("Corrupted save must return Corrupted without crashing", corruptResult is SaveLoadResult.Corrupted)
        tmpDir.deleteRecursively()
    }
}
