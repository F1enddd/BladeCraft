package dev.bladecraft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.bladecraft.anatomy.AnatomyRenderCapture;
import dev.bladecraft.anatomy.AnatomyGeometry;
import dev.bladecraft.anatomy.AnatomyDebugRenderer;
import dev.bladecraft.anatomy.AnatomyProfiles;
import dev.bladecraft.anatomy.ModelSurfaceRecorder;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Publishes the fully animated living-entity model immediately before its normal model draw.
 * The active PoseStack already contains the renderer's world translation, body rotation and scale.
 */
@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
    private static final Logger BLADECRAFT_LOGGER = LoggerFactory.getLogger("bladecraft");
    private static final double CAPTURE_RANGE = 8;
    private static final java.util.Set<String> LOGGED_TYPES = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V",
                    shift = At.Shift.BEFORE
            )
    )
    private void bladecraft$captureAnatomy(LivingEntity entity, float entityYaw, float partialTick,
                                           PoseStack poseStack, MultiBufferSource buffer,
                                           int packedLight, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (entity == null || entity.isRemoved() || entity == minecraft.player) return;
        // Before anything reads or draws damage in a new world.
        dev.bladecraft.anatomy.DamageStore.shared().enter(entity.level());
        var camera = minecraft.gameRenderer.getMainCamera().getPosition();
        // Only mobs the sword could reach: capturing every visible model would cost frame time.
        if (entity.getBoundingBox().distanceToSqr(camera) > CAPTURE_RANGE * CAPTURE_RANGE) return;
        EntityModel<?> model = ((LivingEntityRendererAccessor) this).bladecraft$model();
        if (model == null) return;
        ResourceLocation typeKey = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        // The model draws itself into the recorder with the same pose as the visible draw that follows.
        var recorder = new ModelSurfaceRecorder(AnatomyProfiles.forEntity(typeKey.toString()),
                new dev.bladecraft.anatomy.Vec3d(camera.x, camera.y, camera.z));
        model.renderToBuffer(poseStack, recorder, packedLight, OverlayTexture.NO_OVERLAY, -1);
        AnatomyGeometry geometry = recorder.build();
        if (geometry.parts().isEmpty()) return;
        long frameId = AnatomyRenderCapture.currentFrame();
        AnatomyRenderCapture.shared().publish(entity, frameId, geometry);
        if (LOGGED_TYPES.add(typeKey.toString())) {
            BLADECRAFT_LOGGER.info("Anatomy capture active: type={}, parts={}, regions={}", typeKey,
                    geometry.parts().size(), geometry.parts().stream().map(AnatomyGeometry.Part::region).distinct().toList());
        }
    }

    /** The whole render, dying mobs and layers that redraw the model included, sees this mob's wounds. */
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"))
    private void bladecraft$beginDamage(LivingEntity entity, float entityYaw, float partialTick,
                                        PoseStack poseStack, MultiBufferSource buffer,
                                        int packedLight, CallbackInfo ci) {
        dev.bladecraft.anatomy.DamageStore.shared().enter(entity.level());
        dev.bladecraft.cut.CutRenderer.begin(entity);
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("TAIL"))
    private void bladecraft$drawDamage(LivingEntity entity, float entityYaw, float partialTick,
                                       PoseStack poseStack, MultiBufferSource buffer,
                                       int packedLight, CallbackInfo ci) {
        dev.bladecraft.cut.CutRenderer.end();
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        AnatomyRenderCapture.shared().targets().find(entity, AnatomyRenderCapture.currentFrame())
                .ifPresent(geometry -> AnatomyDebugRenderer.render(entity, geometry, buffer,
                        new dev.bladecraft.anatomy.Vec3d(camera.x, camera.y, camera.z)));
    }

    /** The red overlay of a blade hit ends early; hits from anything else keep the vanilla one. */
    @Inject(method = "getOverlayCoords", at = @At("HEAD"), cancellable = true)
    private static void bladecraft$shortFlash(LivingEntity entity, float whiteProgress,
                                              CallbackInfoReturnable<Integer> cir) {
        if (entity.deathTime == 0 && dev.bladecraft.combat.BladeAttacks.flashOver(entity.getId(),
                entity.level().getGameTime(), entity.hurtTime, entity.hurtDuration)) {
            cir.setReturnValue(OverlayTexture.pack(OverlayTexture.u(whiteProgress), OverlayTexture.v(false)));
        }
    }
}
