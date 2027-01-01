package dev.bladecraft.anatomy;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnatomyFrameClockTest {
    @Test void advancesMonotonically() {
        long first = AnatomyFrameClock.advance();
        long second = AnatomyFrameClock.advance();
        assertEquals(first + 1, second);
        assertEquals(second, AnatomyFrameClock.current());
    }
}
