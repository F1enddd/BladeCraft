package dev.bladecraft.stroke;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws the player's skin arms so that the fists close on the handle. Each arm runs from a
 * shoulder below the screen to the hand, is stretched to that distance and keeps the vanilla
 * thickness.
 */
final class ArmRenderer {
    private static final float THICKNESS = 1f;
    private static final float SHOULDER_X = .55f, SHOULDER_Y = -1f, SHOULDER_Z = -.2f;
    /** Model pixels from the shoulder end of the arm to the middle of the fist. */
    private static final float ARM_PIXELS = 10.5f;

    private ArmRenderer() {}

    static void render(PoseStack poseStack, MultiBufferSource buffers, int light, LocalPlayer player,
                       Vector3f grip, Vector3f axis, boolean twoHanded, boolean mainRight) {
        if (player.isInvisible()) return;
        if (!twoHanded) {
            arm(poseStack, buffers, light, player, grip, mainRight);
            return;
        }
        arm(poseStack, buffers, light, player, new Vector3f(axis).mul(.04f).add(grip), mainRight);
        arm(poseStack, buffers, light, player, new Vector3f(axis).mul(-.1f).add(grip), !mainRight);
    }

    private static void arm(PoseStack poseStack, MultiBufferSource buffers, int light, LocalPlayer player,
                            Vector3f hand, boolean right) {
        float side = right ? 1 : -1;
        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        Vector3f along = new Vector3f(hand).sub(side * SHOULDER_X, SHOULDER_Y, SHOULDER_Z);
        float stretch = Math.clamp(along.length() / (ARM_PIXELS / 16), .9f, 2.4f);
        along.normalize();
        // Vanilla places the arm part at its pivot with a slight z tilt; undo both around the fist.
        float tilt = side * .1f;
        Vector3f fist = new Vector3f(-side * (slim ? .5f : 1) / 16, 8.5f / 16, 0).rotateZ(tilt)
                .add(-side * 5f / 16, (slim ? 2.5f : 2) / 16, 0);

        poseStack.pushPose();
        poseStack.translate(hand.x, hand.y, hand.z);
        poseStack.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), along));
        poseStack.scale(THICKNESS, stretch, THICKNESS);
        poseStack.mulPose(new Quaternionf().rotationZ(-tilt));
        poseStack.translate(-fist.x, -fist.y, -fist.z);
        PlayerRenderer renderer = (PlayerRenderer) Minecraft.getInstance().getEntityRenderDispatcher()
                .getRenderer(player);
        if (right) renderer.renderRightHand(poseStack, buffers, light, player);
        else renderer.renderLeftHand(poseStack, buffers, light, player);
        poseStack.popPose();
    }
}
