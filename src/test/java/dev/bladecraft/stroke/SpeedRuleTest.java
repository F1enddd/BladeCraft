package dev.bladecraft.stroke;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SpeedRuleTest {
    @Test
    void testModeLiftsOnlyTheThresholdAndOnlyWhileOn() {
        assertTrue(.3 < SpeedRule.minSpeed(false, false), "slow touch does not cut");
        assertTrue(.3 >= SpeedRule.minSpeed(true, false), "slow movement cuts in test mode");
        assertEquals(SpeedRule.MIN_CUT_SPEED, SpeedRule.minSpeed(false, false), "off again: as before");
    }

    @Test
    void restingBladeNeverCuts() {
        assertTrue(0 < SpeedRule.minSpeed(true, false));
        assertTrue(0 < SpeedRule.minSpeed(false, true));
    }

    @Test
    void testModeGivesAFullStrengthStrike() {
        assertEquals(3, SpeedRule.strikeSpeed(.3, true, false));
        assertEquals(5, SpeedRule.strikeSpeed(5, true, false));
        assertEquals(.3, SpeedRule.strikeSpeed(.3, false, false));
        assertEquals(3, SpeedRule.strikeSpeed(.3, false, true), "Blade Mode keeps its own pace");
    }
}
