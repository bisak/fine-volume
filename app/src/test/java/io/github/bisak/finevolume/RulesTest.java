package io.github.bisak.finevolume;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.media.AudioAttributes;

import org.junit.Test;

public class RulesTest {
    @Test
    public void aPressMovesOneStep() {
        assertEquals(62, Rules.target(60, 1, 2, 160));
        assertEquals(58, Rules.target(60, -1, 2, 160));
    }

    @Test
    public void theLevelStaysInsideTheRange() {
        assertEquals(160, Rules.target(159, 1, 2, 160));
        assertEquals(0, Rules.target(1, -1, 2, 160));
        assertEquals(0, Rules.target(0, -1, 2, 160));
    }

    @Test
    public void aHoldRisesNoFurtherThanItsCeiling() {
        int ceiling = Rules.holdCeiling(60, 160);
        assertEquals(100, ceiling);
        assertEquals(100, Rules.target(99, 1, 2, ceiling));
        assertEquals(100, Rules.target(100, 1, 2, ceiling));
        assertEquals(160, Rules.holdCeiling(150, 160));
    }

    @Test
    public void aHoldCanAlwaysGoDown() {
        assertEquals(98, Rules.target(100, -1, 2, 100));
        assertEquals(118, Rules.target(120, -1, 2, 100));
    }

    @Test
    public void aLevelAboveTheCeilingDoesNotDropOnTheWayUp() {
        assertEquals(120, Rules.target(120, 1, 2, 100));
    }

    @Test
    public void aSmallRangeStillRises() {
        assertEquals(4, Rules.holdCeiling(3, 3 + 1));
        assertEquals(1, Rules.holdCeiling(0, 2));
    }

    @Test
    public void anUnchangedLevelMeansThePhoneRefused() {
        assertTrue(Rules.refused(60, 62, 60));
        assertFalse(Rules.refused(60, 62, 62));
        assertFalse(Rules.refused(60, 62, 61));
        assertFalse(Rules.refused(0, 0, 0));
    }

    @Test
    public void pausesGrowAndStopGrowing() {
        assertEquals(15_000, Rules.pauseMs(1));
        assertEquals(60_000, Rules.pauseMs(2));
        assertEquals(300_000, Rules.pauseMs(3));
        assertEquals(300_000, Rules.pauseMs(40));
    }

    @Test
    public void ringsAlarmsAndCallsKeepTheirButtons() {
        assertTrue(Rules.belongsToOtherSound(AudioAttributes.USAGE_ALARM));
        assertTrue(Rules.belongsToOtherSound(AudioAttributes.USAGE_NOTIFICATION_RINGTONE));
        assertTrue(Rules.belongsToOtherSound(AudioAttributes.USAGE_VOICE_COMMUNICATION));
        assertFalse(Rules.belongsToOtherSound(AudioAttributes.USAGE_MEDIA));
        assertFalse(Rules.belongsToOtherSound(AudioAttributes.USAGE_GAME));
        assertFalse(Rules.belongsToOtherSound(AudioAttributes.USAGE_NOTIFICATION));
    }

    @Test
    public void shortcutWindowsAreRecognised() {
        assertTrue(Rules.shortcutWindow("com.oplus.screenshot", "android.widget.FrameLayout"));
        assertTrue(Rules.shortcutWindow("com.android.systemui",
                "com.android.systemui.globalactions.GlobalActionsDialogLite$ActionsDialogLite"));
        assertFalse(Rules.shortcutWindow("com.android.systemui",
                "com.android.systemui.volume.VolumeDialogImpl$CustomDialog"));
        assertFalse(Rules.shortcutWindow("com.android.launcher", "com.android.launcher.Launcher"));
    }

    @Test
    public void anUndoNeverRaisesTheVolumeByMoreThanOnePhoneStep() {
        assertTrue(Rules.undoIsSafe(60, 58, 10));
        assertTrue(Rules.undoIsSafe(60, 50, 10));
        assertFalse(Rules.undoIsSafe(60, 48, 10));
        assertFalse(Rules.undoIsSafe(86, 0, 10));
        assertTrue(Rules.undoIsSafe(60, 100, 10));
    }
}
