package dev.bladecraft.mixin;

import dev.bladecraft.combat.ArmKinematics;
import dev.bladecraft.combat.CombatInput;
import dev.bladecraft.combat.Grip;
import dev.bladecraft.combat.SwordDynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.LinkedHashMap;
import java.util.List;

@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
    @Shadow @Final private boolean slim;

    @Unique private ModelPart bladecraft$rightUpper;
    @Unique private ModelPart bladecraft$rightForearm;
    @Unique private ModelPart bladecraft$rightSleeveUpper;
    @Unique private ModelPart bladecraft$rightSleeveForearm;
    @Unique private ModelPart bladecraft$leftUpper;
    @Unique private ModelPart bladecraft$leftForearm;
    @Unique private ModelPart bladecraft$leftSleeveUpper;
    @Unique private ModelPart bladecraft$leftSleeveForearm;

    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void bladecraft$proceduralArmPose(LivingEntity player, float limbSwing, float limbAmount,
                                              float age, float headYaw, float headPitch, CallbackInfo ci) {
        if (player != Minecraft.getInstance().player) return;
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        PlayerModel<?> playerModel = (PlayerModel<?>) (Object) this;
        bladecraft$ensureRigs(model, playerModel);
        SwordDynamics state = CombatInput.current();
        if (state == null || !state.isControlled()) {
            bladecraft$restore(model, playerModel);
            return;
        }

        ArmKinematics.Pose right = ArmKinematics.solve(new dev.bladecraft.combat.Vec3(.25, 1.25, 0),
                state.position().add(new dev.bladecraft.combat.Vec3(0, 1.1, 0)), .36, .36, 1);
        bladecraft$applyArm(model.rightArm, bladecraft$rightUpper, bladecraft$rightForearm,
                playerModel.rightSleeve, bladecraft$rightSleeveUpper, bladecraft$rightSleeveForearm, right,
                state.rotation(), true);
        model.body.yRot = (float) Math.max(-.18, Math.min(.18, -state.velocity().x() * .07));

        if (state.grip() == Grip.TWO_HANDED) {
            ArmKinematics.Pose left = ArmKinematics.solve(new dev.bladecraft.combat.Vec3(-.25, 1.25, 0),
                    state.position().add(new dev.bladecraft.combat.Vec3(-.16, 1.08, -.08)), .36, .36, -1);
            bladecraft$applyArm(model.leftArm, bladecraft$leftUpper, bladecraft$leftForearm,
                    playerModel.leftSleeve, bladecraft$leftSleeveUpper, bladecraft$leftSleeveForearm, left,
                    dev.bladecraft.combat.Vec3.ZERO, false);
        } else {
            bladecraft$restoreArm(model.leftArm, bladecraft$leftUpper, bladecraft$leftForearm,
                    playerModel.leftSleeve, bladecraft$leftSleeveUpper, bladecraft$leftSleeveForearm);
        }
    }

    @Unique
    private void bladecraft$ensureRigs(HumanoidModel<?> model, PlayerModel<?> playerModel) {
        if (bladecraft$rightUpper != null) return;
        float rightX = slim ? -2 : -3;
        float leftX = -1;
        float width = slim ? 3 : 4;
        bladecraft$rightUpper = bladecraft$createRig(model.rightArm, "bladecraft_upper", rightX, width, 40, 16, CubeDeformation.NONE);
        bladecraft$rightForearm = bladecraft$rightUpper.getChild("bladecraft_forearm");
        bladecraft$rightSleeveUpper = bladecraft$createRig(playerModel.rightSleeve, "bladecraft_sleeve_upper", rightX, width,
                40, 32, new CubeDeformation(.25f));
        bladecraft$rightSleeveForearm = bladecraft$rightSleeveUpper.getChild("bladecraft_forearm");
        bladecraft$leftUpper = bladecraft$createRig(model.leftArm, "bladecraft_upper", leftX, width, 32, 48, CubeDeformation.NONE);
        bladecraft$leftForearm = bladecraft$leftUpper.getChild("bladecraft_forearm");
        bladecraft$leftSleeveUpper = bladecraft$createRig(playerModel.leftSleeve, "bladecraft_sleeve_upper", leftX, width,
                48, 48, new CubeDeformation(.25f));
        bladecraft$leftSleeveForearm = bladecraft$leftSleeveUpper.getChild("bladecraft_forearm");
    }

    @Unique
    private ModelPart bladecraft$createRig(ModelPart parent, String name, float x, float width, int u, int v,
                                           CubeDeformation deformation) {
        List<ModelPart.Cube> upperCubes = CubeListBuilder.create().texOffs(u, v)
                .addBox(x, -2, -2, width, 6, 4, deformation).getCubes().stream()
                .map(cube -> cube.bake(64, 64)).toList();
        List<ModelPart.Cube> forearmCubes = CubeListBuilder.create().texOffs(u, v + 6)
                .addBox(x, 0, -2, width, 6, 4, deformation).getCubes().stream()
                .map(cube -> cube.bake(64, 64)).toList();
        ModelPart upper = new ModelPart(upperCubes, new LinkedHashMap<>());
        ModelPart forearm = new ModelPart(forearmCubes, new LinkedHashMap<>());
        forearm.setPos(0, 4, 0);
        ((ModelPartAccessor) (Object) upper).bladecraft$getChildren().put("bladecraft_forearm", forearm);
        ((ModelPartAccessor) (Object) parent).bladecraft$getChildren().put(name, upper);
        return upper;
    }

    @Unique
    private void bladecraft$applyArm(ModelPart arm, ModelPart upper, ModelPart forearm,
                                     ModelPart sleeve, ModelPart sleeveUpper, ModelPart sleeveForearm,
                                     ArmKinematics.Pose pose, dev.bladecraft.combat.Vec3 wristRotation, boolean right) {
        ArmAngles shoulder = bladecraft$angles(pose.upperDirection());
        ArmAngles elbow = bladecraft$angles(pose.forearmDirection());
        arm.skipDraw = true;
        sleeve.skipDraw = true;
        upper.visible = true;
        forearm.visible = true;
        sleeveUpper.visible = true;
        sleeveForearm.visible = true;
        arm.xRot = shoulder.x();
        arm.yRot = shoulder.y();
        arm.zRot = shoulder.z();
        sleeve.xRot = shoulder.x();
        sleeve.yRot = shoulder.y();
        sleeve.zRot = shoulder.z();
        float x = elbow.x() - shoulder.x() + (right ? (float) wristRotation.x() * .25f : 0);
        float y = elbow.y() - shoulder.y() + (right ? (float) wristRotation.y() * .35f : 0);
        float z = elbow.z() - shoulder.z() + (right ? (float) wristRotation.z() * .25f : 0);
        forearm.setRotation(x, y, z);
        sleeveForearm.setRotation(x, y, z);
    }

    @Unique
    private ArmAngles bladecraft$angles(dev.bladecraft.combat.Vec3 direction) {
        double down = Math.max(.05, -direction.y());
        return new ArmAngles((float) -Math.atan2(direction.z(), down), 0,
                (float) Math.atan2(direction.x(), down));
    }

    @Unique
    private void bladecraft$restore(HumanoidModel<?> model, PlayerModel<?> playerModel) {
        bladecraft$restoreArm(model.rightArm, bladecraft$rightUpper, bladecraft$rightForearm,
                playerModel.rightSleeve, bladecraft$rightSleeveUpper, bladecraft$rightSleeveForearm);
        bladecraft$restoreArm(model.leftArm, bladecraft$leftUpper, bladecraft$leftForearm,
                playerModel.leftSleeve, bladecraft$leftSleeveUpper, bladecraft$leftSleeveForearm);
    }

    @Unique
    private void bladecraft$restoreArm(ModelPart arm, ModelPart upper, ModelPart forearm, ModelPart sleeve,
                                       ModelPart sleeveUpper, ModelPart sleeveForearm) {
        arm.skipDraw = false;
        sleeve.skipDraw = false;
        if (upper != null) upper.visible = false;
        if (forearm != null) forearm.visible = false;
        if (sleeveUpper != null) sleeveUpper.visible = false;
        if (sleeveForearm != null) sleeveForearm.visible = false;
    }

    @Unique
    private record ArmAngles(float x, float y, float z) {}
}
