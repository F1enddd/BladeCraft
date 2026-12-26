package dev.bladecraft.mixin;

import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(ModelPart.class)
interface ModelPartAccessor {
    @Accessor("children") Map<String, ModelPart> bladecraft$getChildren();
}
