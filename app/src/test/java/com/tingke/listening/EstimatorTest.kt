package com.tingke.listening

import com.tingke.listening.data.AudioObservation
import com.tingke.listening.data.EstimateStatus
import com.tingke.listening.data.Estimator
import com.tingke.listening.data.HeadphoneKind
import org.junit.Assert.assertEquals
import org.junit.Test

class EstimatorTest {

    private fun obs(
        media: Boolean = true,
        kinds: List<HeadphoneKind> = listOf(HeadphoneKind.BLUETOOTH),
        competing: Boolean = false,
        confirmed: Boolean = true,
        anyConfig: Boolean = true,
        communication: Boolean = false,
    ) = AudioObservation(
        headphoneKinds = kinds,
        hasCompetingExternalOutput = competing,
        musicActive = media,
        mediaUsageConfirmed = confirmed,
        anyPlaybackConfig = anyConfig,
        inCommunicationMode = communication,
    )

    @Test
    fun firstPositiveSampleOnlyWarmsUp() {
        val (firstStatus, firstStreak) = Estimator.nextStatus(null, obs(), 0)
        assertEquals(EstimateStatus.IDLE_HEADPHONES, firstStatus)
        assertEquals(1, firstStreak)

        val (secondStatus, secondStreak) = Estimator.nextStatus(firstStatus, obs(), firstStreak)
        assertEquals(EstimateStatus.COUNTING, secondStatus)
        assertEquals(2, secondStreak)
    }

    @Test
    fun duplicatePositiveCallbackCannotSatisfySecondSampleConfirmation() {
        val (firstStatus, firstStreak) = Estimator.nextStatus(null, obs(), 0)
        assertEquals(EstimateStatus.IDLE_HEADPHONES, firstStatus)
        assertEquals(1, firstStreak)

        val (duplicateStatus, duplicateStreak) = Estimator.nextStatus(
            firstStatus, obs(), firstStreak, positiveSampleEligible = false,
        )
        assertEquals(EstimateStatus.IDLE_HEADPHONES, duplicateStatus)
        assertEquals(1, duplicateStreak)

        val (confirmedStatus, confirmedStreak) = Estimator.nextStatus(
            duplicateStatus, obs(), duplicateStreak, positiveSampleEligible = true,
        )
        assertEquals(EstimateStatus.COUNTING, confirmedStatus)
        assertEquals(2, confirmedStreak)
    }

    @Test
    fun ineligiblePositiveRefreshDoesNotInterruptAnExistingCountedState() {
        val (status, streak) = Estimator.nextStatus(
            EstimateStatus.COUNTING, obs(), 2, positiveSampleEligible = false,
        )
        assertEquals(EstimateStatus.COUNTING, status)
        assertEquals(2, streak)
    }

    @Test
    fun communicationModeNeverCountsEvenWhenMediaAndHeadphoneSignalsArePositive() {
        val result = Estimator.nextStatus(
            EstimateStatus.COUNTING,
            obs(communication = true),
            positiveStreak = 8,
        )
        assertEquals(EstimateStatus.AMBIGUOUS, result.first)
        assertEquals(0, result.second)
    }

    @Test
    fun negativeObservationFreezesImmediately() {
        val (status, streak) = Estimator.nextStatus(EstimateStatus.COUNTING, obs(media = false), 5)
        assertEquals(EstimateStatus.MEDIA_PAUSED, status)
        assertEquals(0, streak)
    }

    @Test
    fun latePositiveAfterPauseNeedsTwoFreshPositives() {
        val (afterPause, streak0) = Estimator.nextStatus(EstimateStatus.MEDIA_PAUSED, obs(), 0)
        assertEquals(EstimateStatus.IDLE_HEADPHONES, afterPause)
        assertEquals(1, streak0)
        val (counting, _) = Estimator.nextStatus(afterPause, obs(), streak0)
        assertEquals(EstimateStatus.COUNTING, counting)
    }

    @Test
    fun mediaPausedPersistsWhileHeadphoneStaysAndNoMusic() {
        val (status, _) = Estimator.nextStatus(EstimateStatus.MEDIA_PAUSED, obs(media = false), 0)
        assertEquals(EstimateStatus.MEDIA_PAUSED, status)
    }

    @Test
    fun ambiguityIsSeparateForMultiCandidateCompetingOrUnconfirmedUsage() {
        val multi = Estimator.nextStatus(
            EstimateStatus.COUNTING,
            obs(kinds = listOf(HeadphoneKind.BLUETOOTH, HeadphoneKind.WIRED)),
            5,
        )
        assertEquals(EstimateStatus.AMBIGUOUS, multi.first)
        assertEquals(0, multi.second)

        assertEquals(EstimateStatus.AMBIGUOUS, Estimator.nextStatus(null, obs(competing = true), 0).first)
        assertEquals(EstimateStatus.AMBIGUOUS, Estimator.nextStatus(null, obs(confirmed = false), 0).first)
    }

    @Test
    fun playingWithNoHeadphoneIsUnconfirmedNotCounted() {
        val result = Estimator.nextStatus(null, obs(kinds = emptyList()), 0)
        assertEquals(EstimateStatus.AMBIGUOUS, result.first)
    }

    @Test
    fun connectedWithoutPlaybackIsIdle() {
        assertEquals(EstimateStatus.IDLE_HEADPHONES, Estimator.nextStatus(null, obs(media = false), 0).first)
    }

    @Test
    fun noHeadphoneAndNoPlaybackIsWaiting() {
        assertEquals(
            EstimateStatus.WAITING_FOR_HEADPHONES,
            Estimator.nextStatus(null, obs(media = false, kinds = emptyList()), 0).first,
        )
    }

    @Test
    fun losingHeadphoneDuringPauseGoesBackToWaiting() {
        assertEquals(
            EstimateStatus.WAITING_FOR_HEADPHONES,
            Estimator.nextStatus(EstimateStatus.MEDIA_PAUSED, obs(media = false, kinds = emptyList()), 0).first,
        )
    }

    @Test
    fun losingHeadphoneWhileCountingStopsCounting() {
        assertEquals(
            EstimateStatus.WAITING_FOR_HEADPHONES,
            Estimator.nextStatus(EstimateStatus.COUNTING, obs(media = false, kinds = emptyList()), 4).first,
        )
    }

    @Test
    fun userPauseAlwaysWins() {
        val result = Estimator.nextStatus(EstimateStatus.COUNTING, obs(), 9, userPaused = true)
        assertEquals(EstimateStatus.USER_PAUSED, result.first)
        assertEquals(0, result.second)
    }

    @Test
    fun continuousConfirmedPositiveStaysCountingWithoutReconfirming() {
        val result = Estimator.nextStatus(EstimateStatus.COUNTING, obs(), 2)
        assertEquals(EstimateStatus.COUNTING, result.first)
        assertEquals(3, result.second)
    }

    @Test
    fun emptyConfigListDuringTrackLoopDoesNotBreakCounting() {
        // Real device observation: the configuration list can be momentarily empty
        // while isMusicActive stays true during a track loop. This is not negative.
        val result = Estimator.nextStatus(
            EstimateStatus.COUNTING,
            obs(confirmed = false, anyConfig = false),
            4,
        )
        assertEquals(EstimateStatus.COUNTING, result.first)
        assertEquals(5, result.second)
    }

    @Test
    fun nonMediaConfigurationsWhileMusicActiveStayAmbiguous() {
        val result = Estimator.nextStatus(
            EstimateStatus.COUNTING,
            obs(confirmed = false, anyConfig = true),
            4,
        )
        assertEquals(EstimateStatus.AMBIGUOUS, result.first)
        assertEquals(0, result.second)
    }

    @Test
    fun pauseAfterAmbiguousPlaybackStillRecordsMediaPaused() {
        val result = Estimator.nextStatus(
            EstimateStatus.AMBIGUOUS,
            obs(media = false),
            0,
        )
        assertEquals(EstimateStatus.MEDIA_PAUSED, result.first)
    }
}
