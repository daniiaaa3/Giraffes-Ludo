package Model;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Targeted regression cases for recording and the read-only training workflow. */
class MatchReviewTest {
    @TempDir Path directory;

    @Test void recordingUsesRealResultsOnAllBoardsAndModes() {
        MatchReviewChecks.recordingsAcrossBoards();
    }

    @Test void strategyPracticeReconstructsActualLegalChoices() {
        MatchReviewChecks.decisionPractice();
    }

    @Test void recordingDoesNotRelaxNormalSaveConstraints() {
        MatchReviewChecks.viewOnlyPosition();
    }

    @Test void questionVersionsAndComputerIdentityRemainSeparate() {
        MatchReviewChecks.questionPayloadAndHumanProfiles();
    }

    @Test void surpriseUltraBoostDecisionUsesOriginalSpecialRules() {
        MatchReviewChecks.surpriseDecision();
    }

    @Test void timelineFiltersAndStatisticsAreConsistent() {
        MatchReviewChecks.timelineAndAnalytics();
    }

    @Test void resumedSegmentsAndHumanExportsAreAccuratelyIdentified() {
        MatchReviewChecks.resumedAndCsv();
    }

    @Test void invalidFramesAreRejected() {
        MatchReviewChecks.rejectsBadFrames();
    }

    @Test void replayArchiveHandlesCorruptionAndIdempotentWrites() throws Exception {
        MatchReviewChecks.repository(directory.resolve("reviews.db"));
    }
}
