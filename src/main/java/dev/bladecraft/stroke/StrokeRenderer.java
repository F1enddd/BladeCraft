package dev.bladecraft.stroke;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws the two stroke visuals. The blade renders inside the first-person hand pass with
 * the vanilla display transform, so the grip sits exactly where vanilla holds the sword -
 * attached to the character's hand and its bobbing, not to the screen. The whole sword is
 * then rotated about that grip point so the blade points along the last stroke segment:
 * the handle stays in the fist and only the tip sweeps the trail. The trail itself renders
 * in the GUI pass as translucent quads on top of the HUD.
 */
public final class StrokeRenderer {
    /** The sprite diagonal of standard sword item models: handle at the bottom-left, tip at the top-right. */
    private static final Vector3f HANDLE_CORNER = new Vector3f(-0.5f, -0.5f, 0);
    private static final Vector3f TIP_CORNER = new Vector3f(0.5f, 0.5f, 0);

    /** What the last blade render did, in the hand-pass space; read by the Test Lab checks. */
    public record BladeDebug(double handleX, double handleY, double handleZ,
                             double tipX, double tipY, double tipZ) {
        public double bladeLength() {
            return Math.hypot(tipX - handleX, Math.hypot(tipY - handleY, tipZ - handleZ));
        }
        public double directionX() { return tipX - handleX; }
        public double directionY() { return tipY - handleY; }
        public double directionZ() { return tipZ - handleZ; }
    }

    private static volatile BladeDebug lastBlade;

    public static BladeDebug lastBlade() { return lastBlade; }

    private StrokeRenderer() {}

    /** Called instead of the vanilla main-hand item render while a stroke is live. */
    public static void renderBlade(PoseStack poseStack, MultiBufferSource bufferSource, int light,
                                   ItemStack sword, boolean rightHand) {
        ScreenStroke stroke = StrokeClient.stroke();
        if (stroke.head() == null) return;
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) return;

        ItemDisplayContext context = rightHand ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        BakedModel model = minecraft.getItemRenderer().getModel(sword, player.level(), player, player.getId());
        ItemTransform transform = model.getTransforms().getTransform(context);

        // Replicates ItemTransform.apply: mirrored translation and y/z rotation for the left hand.
        float rotX = transform.rotation.x() * (float) (Math.PI / 180.0);
        float rotY = transform.rotation.y() * (float) (Math.PI / 180.0);
        float rotZ = transform.rotation.z() * (float) (Math.PI / 180.0);
        float translateX = transform.translation.x();
        if (!rightHand) {
            rotY = -rotY;
            rotZ = -rotZ;
            translateX = -translateX;
        }
        Matrix4f display = new Matrix4f()
                .translation(translateX, transform.translation.y(), transform.translation.z())
                .rotationXYZ(rotX, rotY, rotZ)
                .scale(transform.scale.x(), transform.scale.y(), transform.scale.z());
        Vector3f grip = display.transformPosition(new Vector3f(HANDLE_CORNER));
        Vector3f restTip = display.transformPosition(new Vector3f(TIP_CORNER));
        Vector3f restDirection = restTip.sub(grip, new Vector3f());

        double[] direction = BladeFollow.viewDirection(stroke.aimX(), stroke.aimY());
        Quaternionf swing = new Quaternionf().rotationTo(restDirection,
                new Vector3f((float) direction[0], (float) direction[1], (float) direction[2]));
        Vector3f tip = swing.transform(restTip.sub(grip, new Vector3f())).add(grip);
        lastBlade = new BladeDebug(grip.x, grip.y, grip.z, tip.x, tip.y, tip.z);

        poseStack.pushPose();
        poseStack.translate(grip.x, grip.y, grip.z);
        poseStack.mulPose(swing);
        poseStack.translate(-grip.x, -grip.y, -grip.z);
        minecraft.getItemRenderer().renderStatic(player, sword, context, !rightHand, poseStack,
                bufferSource, player.level(), light, OverlayTexture.NO_OVERLAY,
                player.getId() + context.ordinal());
        poseStack.popPose();
    }

    /** Called at the tail of the GUI pass; draws and flushes the fading trail. */
    public static void renderTrail(GuiGraphics guiGraphics) {
        ScreenStroke stroke = StrokeClient.stroke();
        var path = stroke.path();
        if (path.isEmpty()) return;
        var quads = TrailGeometry.ribbon(path, Blaze3D.getTime());
        if (quads.isEmpty()) return;
        var matrix = guiGraphics.pose().last().pose();
        var buffer = guiGraphics.bufferSource().getBuffer(RenderType.guiOverlay());
        for (TrailGeometry.Quad quad : quads) {
            buffer.addVertex(matrix, (float) quad.x1(), (float) quad.y1(), 0).setColor(quad.color1());
            buffer.addVertex(matrix, (float) quad.x2(), (float) quad.y2(), 0).setColor(quad.color2());
            buffer.addVertex(matrix, (float) quad.x3(), (float) quad.y3(), 0).setColor(quad.color3());
            buffer.addVertex(matrix, (float) quad.x4(), (float) quad.y4(), 0).setColor(quad.color4());
        }
        guiGraphics.flush();
    }
}
