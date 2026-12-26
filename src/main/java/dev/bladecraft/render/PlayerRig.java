package dev.bladecraft.render;

import dev.bladecraft.combat.HandPose;
import dev.bladecraft.combat.PlayerFrames;
import dev.bladecraft.combat.PlayerSpace;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static dev.bladecraft.render.PoseMatrices.vector;

/** One instance per baked PlayerModel. Only the local player's render pass may own it. */
public final class PlayerRig {
    private final PlayerModel<?> model;
    private final ArmRig right, left, rightSleeve, leftSleeve;
    private PoseMatrices.Bones rightBones, leftBones;
    private float oldBodyYaw, oldJacketYaw;
    private Matrix4f held;
    private boolean supporting;

    public PlayerRig(PlayerModel<?> model, boolean slim) {
        this.model = model;
        int width = slim ? 3 : 4;
        right = new ArmRig(model.rightArm, width, 40, 16, 0, 64, false);
        left = new ArmRig(model.leftArm, width, 32, 48, 0, 64, false);
        rightSleeve = new ArmRig(model.rightSleeve, width, 40, 32, .25f, 64, false);
        leftSleeve = new ArmRig(model.leftSleeve, width, 48, 48, .25f, 64, false);
    }

    public Matrix4f held() { return held; }
    public boolean supporting() { return supporting; }
    public PoseMatrices.Bones bones(HumanoidArm arm) { return arm == HumanoidArm.RIGHT ? rightBones : leftBones; }

    public void bind(PlayerFrames.View view, Matrix4f item) {
        restore();
        held = item;
        oldBodyYaw = model.body.yRot;
        oldJacketYaw = model.jacket.yRot;
        HandPose pose = view.pose();
        PlayerSpace space = view.space();
        float weight = (float) view.weight();
        model.body.yRot = model.jacket.yRot = (float) pose.torsoYaw() * weight;
        boolean mainRight = !space.leftHanded();
        attach(mainRight, space, pose.main(), PoseMatrices.grip(item), weight);
        supporting = pose.support() > 0;
        if (supporting) {
            Vector3f wrist = vector(space.model(pose.other().joints().wrist()));
            Vector3f offset = PoseMatrices.pixel(item, 1.25).sub(vector(space.model(pose.weapon().secondGrip())));
            wrist.fma((float) pose.support(), offset);
            attach(!mainRight, space, pose.other(), wrist, weight);
        }
    }

    private void attach(boolean isRight, PlayerSpace frame, HandPose.Arm arm, Vector3f wrist, float weight) {
        Vector3f shoulder = vector(frame.model(arm.shoulder()));
        Vector3f elbow = shoulder.lerp(wrist, .5f, new Vector3f())
                .lerp(vector(frame.model(arm.joints().elbow())), weight);
        var bones = PoseMatrices.bones(shoulder, elbow, wrist);
        if (isRight) {
            rightBones = bones;
            right.apply(bones);
            rightSleeve.apply(bones);
        } else {
            leftBones = bones;
            left.apply(bones);
            leftSleeve.apply(bones);
        }
    }

    public void restore() {
        if (held == null) return;
        right.restore();
        left.restore();
        rightSleeve.restore();
        leftSleeve.restore();
        model.body.yRot = oldBodyYaw;
        model.jacket.yRot = oldJacketYaw;
        held = null;
        rightBones = leftBones = null;
        supporting = false;
    }
}
