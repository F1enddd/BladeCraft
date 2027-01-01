package dev.bladecraft.mixin;

import dev.bladecraft.cut.CutRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.bladecraft.anatomy.ModelSurfaceRecorder;
import dev.bladecraft.anatomy.NamedModelPart;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;

/** Keeps each part's vanilla name and tells an anatomy recorder which part is drawing. */
@Mixin(ModelPart.class)
abstract class ModelPartMixin implements NamedModelPart {
    @Shadow @Final private List<ModelPart.Cube> cubes;
    @Unique private String bladecraft$name;

    @Override public String bladecraft$name() { return bladecraft$name; }
    @Override public void bladecraft$name(String name) { bladecraft$name = name; }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void bladecraft$nameChildren(List<ModelPart.Cube> cubes, Map<String, ModelPart> children, CallbackInfo ci) {
        children.forEach((name, child) -> ((NamedModelPart) (Object) child).bladecraft$name(name));
    }

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V",
            at = @At("HEAD"))
    private void bladecraft$beginPart(PoseStack pose, VertexConsumer consumer, int light, int overlay, int color,
                                      CallbackInfo ci) {
        if (consumer instanceof ModelSurfaceRecorder recorder) recorder.beginPart(bladecraft$name);
    }

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V",
            at = @At("RETURN"))
    private void bladecraft$endPart(PoseStack pose, VertexConsumer consumer, int light, int overlay, int color,
                                    CallbackInfo ci) {
        if (consumer instanceof ModelSurfaceRecorder recorder) recorder.endPart();
    }

    /** Here the pose is the part's own, after translateAndRotate. */
    @Inject(method = "compile", at = @At("HEAD"), cancellable = true)
    private void bladecraft$partPose(PoseStack.Pose pose, VertexConsumer consumer, int light, int overlay, int color,
                                     CallbackInfo ci) {
        if (consumer instanceof ModelSurfaceRecorder recorder) recorder.partPose(pose, cubes);
        else if (CutRenderer.draw(cubes, pose, consumer, light, overlay, color)) ci.cancel();
    }
}
