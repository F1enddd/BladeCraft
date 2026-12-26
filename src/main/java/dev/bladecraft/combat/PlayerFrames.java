package dev.bladecraft.combat;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/** Reads player state without consulting the detached third-person camera. */
public final class PlayerFrames {
    private PlayerFrames() {}

    public static PlayerSpace capture(AbstractClientPlayer player, float partialTick) {
        var feet = player.getPosition(partialTick);
        return new PlayerSpace(new Vec3(feet.x, feet.y, feet.z),
                Math.toRadians(Mth.rotLerp(partialTick, player.yRotO, player.getYRot())),
                Math.toRadians(Mth.lerp(partialTick, player.xRotO, player.getXRot())),
                Math.toRadians(Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot)),
                player.getEyeHeight(), player.getScale(), player.isCrouching(),
                player.getSkin().model() == PlayerSkin.Model.SLIM, player.getMainArm() == HumanoidArm.LEFT);
    }

    public record View(PlayerSpace space, HandPose pose, double weight) {}
}
