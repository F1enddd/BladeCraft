package dev.bladecraft.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.bladecraft.combat.PlayerFrames;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4f;

/** Renders the equipped stack (including its foil) at the same pivot as both skinned model arms. */
public final class BladeRenderer {
    private BladeRenderer() {}

    public static void firstPerson(AbstractClientPlayer player, PlayerFrames.View view, float equip,
                                   PoseStack stack, MultiBufferSource buffers, int light) {
        PlayerRenderer renderer = (PlayerRenderer) Minecraft.getInstance().getEntityRenderDispatcher()
                .<AbstractClientPlayer>getRenderer(player);
        var model = renderer.getModel();
        var rig = ((PlayerRigAccess) model).bladecraft$rig();
        Matrix4f camera = PoseMatrices.modelToCamera(view.space());
        Matrix4f item = itemMatrix(player, model, view, true, equip);
        stack.pushPose();
        try {
            stack.mulPose(camera);
            rig.bind(view, item);
            if (!player.isInvisible()) {
                renderArm(player, model, player.getMainArm(), stack, buffers, light);
                if (rig.supporting()) renderArm(player, model, player.getMainArm().getOpposite(), stack, buffers, light);
            }
            renderItem(player, item, stack, buffers, light);
        } finally {
            rig.restore();
            stack.popPose();
        }
    }

    private static void renderArm(AbstractClientPlayer player, PlayerModel<?> model, HumanoidArm arm, PoseStack stack,
                                  MultiBufferSource buffers, int light) {
        boolean right = arm == HumanoidArm.RIGHT;
        ModelPart skin = right ? model.rightArm : model.leftArm;
        ModelPart sleeve = right ? model.rightSleeve : model.leftSleeve;
        var texture = player.getSkin().texture();
        boolean showSkin = skin.visible, showSleeve = sleeve.visible;
        try {
            skin.visible = true;
            sleeve.visible = player.isModelPartShown(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE);
            skin.render(stack, buffers.getBuffer(RenderType.entitySolid(texture)), light, OverlayTexture.NO_OVERLAY);
            sleeve.render(stack, buffers.getBuffer(RenderType.entityTranslucent(texture)), light, OverlayTexture.NO_OVERLAY);
        } finally {
            skin.visible = showSkin;
            sleeve.visible = showSleeve;
        }
    }

    public static void renderItem(AbstractClientPlayer player, Matrix4f item, PoseStack stack,
                                  MultiBufferSource buffers, int light) {
        stack.pushPose();
        try {
            stack.mulPose(item);
            Minecraft.getInstance().getItemRenderer().renderStatic(player, player.getMainHandItem(),
                    ItemDisplayContext.NONE, false, stack, buffers, player.level(), light,
                    OverlayTexture.NO_OVERLAY, player.getId());
        } finally {
            stack.popPose();
        }
    }

    public static Matrix4f itemMatrix(AbstractClientPlayer player, PlayerModel<?> model, PlayerFrames.View view,
                                      boolean first, float equip) {
        Matrix4f controlled = PoseMatrices.weapon(view.space(), view.pose().weapon());
        if (view.weight() >= 1) return controlled;
        // Reconstruct vanilla's neutral endpoint only during the blend. The baked model supplies
        // its own display transform, which would otherwise rotate an already posed blade twice.
        boolean left = player.getMainArm() == HumanoidArm.LEFT;
        int side = left ? -1 : 1;
        PoseStack vanilla = new PoseStack();
        ItemDisplayContext context;
        if (first) {
            vanilla.mulPose(PoseMatrices.modelToCamera(view.space()).invert());
            vanilla.translate(side * .56f, -.52f - .6f * equip, -.72f);
            context = left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        } else {
            model.translateToHand(player.getMainArm(), vanilla);
            vanilla.mulPose(Axis.XN.rotationDegrees(90));
            vanilla.mulPose(Axis.YP.rotationDegrees(180));
            vanilla.translate(side / 16f, .125f, -.625f);
            context = left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        }
        var baked = Minecraft.getInstance().getItemRenderer().getModel(player.getMainHandItem(),
                player.level(), player, player.getId());
        baked.getTransforms().getTransform(context).apply(left, vanilla);
        return PoseMatrices.blend(vanilla.last().pose(), controlled, (float) view.weight());
    }
}
