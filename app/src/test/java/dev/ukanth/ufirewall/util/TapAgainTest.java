package dev.ukanth.ufirewall.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TapAgainTest {

    private final TapAgain t = new TapAgain();

    @Test
    public void secondTapConfirmsOnce() {
        assertFalse(t.tap(1000));
        assertTrue(t.isWaiting(1500));
        assertTrue(t.tap(2000));
        assertFalse(t.isWaiting(2000));
        assertFalse(t.tap(3000));
    }

    @Test
    public void accidentalDoubleTapIsIgnored() {
        assertFalse(t.tap(1000));
        assertFalse(t.tap(1000 + TapAgain.MIN_GAP_MS - 1));
        assertTrue(t.tap(1000 + TapAgain.MIN_GAP_MS));
    }

    @Test
    public void lateTapStartsOver() {
        assertFalse(t.tap(0));
        assertFalse(t.tap(TapAgain.WINDOW_MS));
        assertTrue(t.tap(TapAgain.WINDOW_MS + 1000));
    }

    @Test
    public void resetForgetsTheFirstTap() {
        assertFalse(t.tap(1000));
        t.reset();
        assertFalse(t.isWaiting(1500));
        assertFalse(t.tap(2000));
    }
}
