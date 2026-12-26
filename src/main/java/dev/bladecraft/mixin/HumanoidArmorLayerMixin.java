package dev.bladecraft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.bladecraft.render.ArmRig;
import dev.bladecraft.render.PlayerRigAccess;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidArmorLayer.class)
abstract class HumanoidArmorLayerMixin {
    @Unique private ArmRig bladecraft$right;
    @Unique private ArmRig bladecraft$left;

    @Inject(method = "setPartVisibility", at = @At("TAIL"))
    private void bladecraft$chestplate(HumanoidModel<?> armor, EquipmentSlot slot, CallbackInfo ci) {
        if (slot != EquipmentSlot.CHEST) return;
        var model = ((HumanoidArmorLayer<?, ?, ?>) (Object) this).getParentModel();
        if (!(model instanceof PlayerRigAccess access)) return;
        var rig = access.bladecraft$existingRig();
        if (rig == null || rig.held() == null) return;
        if (bladecraft$right == null) {
            bladecraft$right = new ArmRig(armor.rightArm, 4, 40, 16, 1, 32, false);
            bladecraft$left = new ArmRig(armor.leftArm, 4, 40, 16, 1, 32, true);
        }
        if (rig.bones(HumanoidArm.RIGHT) != null) bladecraft$right.apply(rig.bones(HumanoidArm.RIGHT));
        if (rig.bones(HumanoidArm.LEFT) != null) bladecraft$left.apply(rig.bones(HumanoidArm.LEFT));
    }

    @Inject(method = "renderArmorPiece", at = @At("RETURN"))
    private void bladecraft$restore(PoseStack stack, MultiBufferSource buffers, LivingEntity player,
                                    EquipmentSlot slot, int light, HumanoidModel<?> armor, CallbackInfo ci) {
        if (bladecraft$right != null && slot == EquipmentSlot.CHEST) {
            bladecraft$right.restore();
            bladecraft$left.restore();
        }
    }
}
