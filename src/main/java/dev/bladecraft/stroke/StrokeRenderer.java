package dev.bladecraft.stroke;

import com.mojang.blaze3d.Blaze3D;
import dev.bladecraft.blade.BladeModeClient;
import com.mojang.blaze3d.systems.RenderSystem;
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
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws the two stroke visuals. The blade renders inside the first-person hand pass with
 * the vanilla display transform; the grip sits in the hand position and the tip aims at the
 * cursor, see {@link BladeFollow}. The trail renders in the GUI pass on top of the HUD.
 */
public final class StrokeRenderer {
    /** Standard sword sprites run diagonally; the fist holds the handle a little above the pommel. */
    private static final Vector3f GRIP_POINT = new Vector3f(-0.3f, -0.3f, 0);
    private static final Vector3f TIP_CORNER = new Vector3f(0.47f, 0.47f, 0);

    /** What the last blade render did, in the hand-pass space; read by the Test Lab checks. */
    public record BladeDebug(double handleX, double handleY, double handleZ,
                             double tipX, double tipY, double tipZ,
                             double gripShift, double tipError) {
        public double bladeLength() {
            return Math.hypot(tipX - handleX, Math.hypot(tipY - handleY, tipZ - handleZ));
        }
        public double directionX() { return tipX - handleX; }
        public double directionY() { return tipY - handleY; }
        public double directionZ() { return tipZ - handleZ; }
    }

    private static volatile BladeDebug lastBlade;

    public static BladeDebug lastBlade() { return lastBlade; }

    private static double[] previousDirection;
    private static double previousPress, previousTime;
    private static double[] previousNormal = {0, 0, 1};

    private static double flatSide = 1;

    private StrokeRenderer() {}

    /** Called instead of the vanilla main-hand item render while a stroke is live or in the two-handed stance. */
    public static void renderBlade(PoseStack poseStack, MultiBufferSource bufferSource, int light,
                                   ItemStack sword, boolean rightHand) {
        ScreenStroke stroke = StrokeClient.stroke();
        boolean cutting = stroke.isActive() && stroke.head() != null;
        boolean twoHanded = StrokeClient.twoHanded();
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
                .rotateXYZ(rotX, rotY, rotZ)
                .scale(transform.scale.x(), transform.scale.y(), transform.scale.z());
        Vector3f gripModel = display.transformPosition(new Vector3f(GRIP_POINT));
        Vector3f restAxis = display.transformPosition(new Vector3f(TIP_CORNER)).sub(gripModel);
        float length = restAxis.length();
        restAxis.normalize();
        Vector3f restNormal = display.transformDirection(new Vector3f(0, 0, 1)).normalize();

        Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(poseStack.last().pose());
        Vector3f eye = new Matrix4f(view).invert().transformPosition(new Vector3f());
        double side = twoHanded ? 0 : rightHand ? 1 : -1;
        double[] rest = {side * BladeFollow.REST_X, twoHanded ? BladeFollow.CENTER_Y : BladeFollow.REST_Y,
                BladeFollow.REST_Z};

        Vector3f grip, axis, normal;
        if (!cutting) {
            // Guard: blade up and forward, cutting edge to the front.
            grip = vector(rest);
            axis = new Vector3f((float) side * -.2f, .75f, -.63f).normalize();
            Vector3f edgeForward = new Vector3f(-1, 0, 0);
            edgeForward.sub(new Vector3f(axis).mul(edgeForward.dot(axis))).normalize();
            Vector3f toEye = eye.sub(grip, new Vector3f());
            double facing = edgeForward.dot(toEye) < 0 ? -1 : 1;
            normal = vector(BladeFollow.showFlat(array(axis), array(edgeForward), array(toEye), facing));
        } else {
            // Cursor ray in the current pose space, bobbing included.
            Matrix4f clip = new Matrix4f(RenderSystem.getProjectionMatrix()).mul(view);
            Matrix4f unproject = new Matrix4f(clip).invert();
            StrokePoint head = stroke.head();
            BladeFollow.Pose pose = solve(unproject, stroke, head, rest, length);
            BladeFollow.Pose before = solve(unproject, stroke, stroke.segmentStart(), rest, length);

            double now = Blaze3D.getTime();
            double[] direction = pose.direction();
            double maxAngle = Math.PI;
            if (previousDirection != null && previousPress == stroke.pressedAt()) {
                maxAngle = BladeFollow.MAX_TURN_RATE * Math.max(0, now - previousTime);
                direction = BladeFollow.rotateTowards(previousDirection, direction, maxAngle);
            } else {
                previousNormal = array(eye.sub(vector(pose.grip()), new Vector3f()).normalize());
            }
            previousDirection = direction;
            previousPress = stroke.pressedAt();
            previousTime = now;

            // The tip stays on the cursor even while the turn is smoothed: the hand takes up the difference.
            Vector3f tip = vector(pose.direction()).mul(length).add(vector(pose.grip()));
            axis = vector(direction);
            grip = new Vector3f(axis).mul(-length).add(tip);

            // Roll: the edge leads the way the tip actually travels through space.
            Vector3f motion = new Vector3f(tip)
                    .sub(vector(before.direction()).mul(length).add(vector(before.grip())));
            previousNormal = BladeFollow.bladeNormal(direction, array(motion), previousNormal, maxAngle);
            normal = vector(previousNormal);
            if (twoHanded) {
                Vector3f toEye = eye.sub(new Vector3f(axis).mul(length / 2).add(grip), new Vector3f());
                float facing = normal.dot(toEye) / toEye.length();
                if (Math.abs(facing) > BladeFollow.MIN_FLAT) flatSide = Math.signum(facing);
                normal = vector(BladeFollow.showFlat(direction, previousNormal, array(toEye), flatSide));
            }

            // Blade Mode attacks by its own plan; the blade still cuts where it goes through a body.
            Vector3f wantedGrip = new Vector3f(grip);
            BladeHits.sweep(view, grip, tip, stroke, !BladeModeClient.active());
            // Stopped by a surface: the sword keeps its length and points from the hand to the free tip.
            axis = new Vector3f(tip).sub(grip).normalize();
            grip = new Vector3f(axis).mul(-length).add(tip);
            previousDirection = array(axis);

            Vector3f tipNdc = clip.transformProject(new Vector3f(tip));
            double tipError = Math.hypot((tipNdc.x - (head.x() / stroke.width() * 2 - 1)) * stroke.width() / 2,
                    (tipNdc.y - (1 - head.y() / stroke.height() * 2)) * stroke.height() / 2);
            double gripShift = Math.hypot(wantedGrip.x - rest[0],
                    Math.hypot(wantedGrip.y - rest[1], wantedGrip.z - rest[2]));
            lastBlade = new BladeDebug(grip.x, grip.y, grip.z, tip.x, tip.y, tip.z, gripShift, tipError);
        }
        Quaternionf swing = basis(axis, normal).mul(basis(restAxis, restNormal).transpose())
                .getNormalizedRotation(new Quaternionf());

        poseStack.pushPose();
        poseStack.translate(grip.x, grip.y, grip.z);
        poseStack.mulPose(swing);
        poseStack.translate(-gripModel.x, -gripModel.y, -gripModel.z);
        minecraft.getItemRenderer().renderStatic(player, sword, context, !rightHand, poseStack,
                bufferSource, player.level(), light, OverlayTexture.NO_OVERLAY,
                player.getId() + context.ordinal());
        poseStack.popPose();
        ArmRenderer.render(poseStack, bufferSource, light, player, grip, axis, twoHanded, rightHand);
    }

    private static BladeFollow.Pose solve(Matrix4f unproject, ScreenStroke stroke, StrokePoint point,
                                          double[] rest, double length) {
        float x = (float) (point.x() / stroke.width() * 2 - 1);
        float y = (float) (1 - point.y() / stroke.height() * 2);
        Vector3f near = unproject.transformProject(new Vector3f(x, y, -1));
        Vector3f far = unproject.transformProject(new Vector3f(x, y, 0));
        return BladeFollow.solve(array(near), array(far.sub(near)), rest, length);
    }

    private static Matrix3f basis(Vector3f axis, Vector3f normal) {
        return new Matrix3f(axis, normal, axis.cross(normal, new Vector3f()));
    }

    private static double[] array(Vector3f v) { return new double[]{v.x, v.y, v.z}; }

    private static Vector3f vector(double[] v) { return new Vector3f((float) v[0], (float) v[1], (float) v[2]); }

    /** Called at the tail of the GUI pass; draws and flushes the fading trail. */
    public static void renderTrail(GuiGraphics guiGraphics) {
        ScreenStroke stroke = StrokeClient.stroke();
        var path = stroke.path();
        if (path.isEmpty() || BladeModeClient.active()) return;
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
