package dev.bladecraft.combat;

/** Platform-independent input adapter; tests can inject held-button and mouse events without desktop input. */
public final class WeaponController {
    private final SwordDynamics dynamics = new SwordDynamics();
    private Vec3 target = new Vec3(.35, -.25, .55);
    private Vec3 targetRotation = new Vec3(-.2, 0, .1);

    public SwordDynamics dynamics() { return dynamics; }
    public void setGrip(Grip grip) { dynamics.setGrip(grip); }

    public void acceptInput(boolean attackHeld, boolean swordInMainHand, double mouseDx, double mouseDy) {
        if (!dynamics.isControlled()) {
            target = dynamics.position();
            targetRotation = dynamics.rotation();
        }
        dynamics.setControlled(attackHeld && swordInMainHand);
        if (!dynamics.isControlled()) return;
        target = SwordDynamics.softJointTarget(target.add(new Vec3(mouseDx * .018, -mouseDy * .018, 0)).clampLength(1.45));
        targetRotation = SwordDynamics.softAngleTarget(targetRotation.add(new Vec3(-mouseDy * .035, mouseDx * .035, mouseDx * .018)));
    }

    public void drive(BladeMode.Pose pose) {
        dynamics.setControlled(true);
        target = pose.position();
        targetRotation = pose.rotation();
    }

    public void step(double deltaSeconds) {
        dynamics.step(target, targetRotation, deltaSeconds);
    }
}
