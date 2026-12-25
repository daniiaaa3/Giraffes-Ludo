package Model;

import org.junit.jupiter.api.Test;

class GigiOpponentTest {
    @Test void soloConfiguration() { SoloModelChecks.configuration(); }
    @Test void legalMovesForEveryBoardAndSkill() { SoloModelChecks.legalMoves(); }
    @Test void prioritizesFinishingAndHandlesEmptyTargets() { SoloModelChecks.priorities(); }
    @Test void obeysCaptureAndDoubleBlockRules() { SoloModelChecks.capturesAndBlocks(); }
    @Test void simulatedAnswersAreValidAndSkillBased() { SoloModelChecks.questions(); }
}
