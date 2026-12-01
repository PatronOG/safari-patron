package safaripatron.resources

import safaripatron.hud.Objectives
import safaripatron.safari.Run
import kotlin.test.*

class ObjectiveGemScopeTest {
    @AfterTest fun cleanup() { Objectives.placedGems.clear(); Run.end() }

    @Test fun newRunClearsPodiumsBeforeObjectivesTickHasRun() {
        Run.start(); Objectives.placedGems.add(DropKind.PURPLE)
        Run.start()
        // FloorDrops ticks before Objectives. Reading the podium snapshot must
        // not permanently copy the old run's gem into the new ResourceNeeds.
        val needs = ResourceNeeds(); Objectives.placedGems.forEach(needs::placed)
        assertFalse(needs.hasGem(DropKind.PURPLE)); assertTrue(Objectives.placedGems.isEmpty())
    }
    @Test fun aCurrentRunPlacementSurvivesRepeatedReads() {
        Run.start(); Objectives.placedGems.add(DropKind.LIME)
        assertEquals(setOf(DropKind.LIME), Objectives.placedGems)
        val needs = ResourceNeeds(); Objectives.placedGems.forEach(needs::placed)
        needs.inventory(emptyMap()); assertTrue(needs.hasGem(DropKind.LIME))
    }
}
