package dev.bladecraft.stroke;

/** How fast a contact must be to cut, and how much force it then has. Test mode changes only this. */
final class SpeedRule {
    /** A touch counts as a cut from this mouse speed, in screen heights per second. */
    static final double MIN_CUT_SPEED = 1.5;
    /** Test mode still wants the blade to move: a resting blade never cuts. */
    static final double MIN_MOVING_SPEED = .02;
    /** The speed with strength factor 1; also the fixed pace of a planned Blade Mode cut. */
    static final double REFERENCE_SPEED = 3;

    private SpeedRule() {}

    /** @param planned a Blade Mode segment: its pace is not the player's */
    static double minSpeed(boolean testMode, boolean planned) {
        return planned || testMode ? MIN_MOVING_SPEED : MIN_CUT_SPEED;
    }

    static double strikeSpeed(double speed, boolean testMode, boolean planned) {
        if (planned) return REFERENCE_SPEED;
        return testMode ? Math.max(speed, REFERENCE_SPEED) : speed;
    }
}
