package dev.bladecraft.combat;

public enum Grip {
    ONE_HANDED(1.0, 1.0, 0.9),
    TWO_HANDED(1.55, 0.55, 0.85);

    final double inertia;
    final double acceleration;
    final double returnStrength;

    Grip(double inertia, double acceleration, double returnStrength) {
        this.inertia = inertia;
        this.acceleration = acceleration;
        this.returnStrength = returnStrength;
    }
}
