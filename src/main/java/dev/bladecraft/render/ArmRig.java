package dev.bladecraft.render;

import dev.bladecraft.mixin.ModelPartAccessor;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import org.joml.Vector3f;

import java.util.LinkedHashMap;

/** Two skin segments attached to an existing arm, sleeve or chestplate part. */
public final class ArmRig {
    private final ModelPart parent;
    private final ModelPart upper, lower;
    private PartPose original;
    private boolean skipped;
    private float scaleX, scaleY, scaleZ;

    public ArmRig(ModelPart parent, int width, int u, int v, float dilation, int textureHeight, boolean mirror) {
        this.parent = parent;
        upper = segment(width, u, v, -1, dilation, textureHeight, mirror);
        lower = segment(width, u, v + 6, 0, dilation, textureHeight, mirror);
        var children = ((ModelPartAccessor) (Object) parent).bladecraft$getChildren();
        children.put("bladecraft_upper", upper);
        children.put("bladecraft_forearm", lower);
    }

    private static ModelPart segment(int width, int u, int v, int y, float dilation, int textureHeight, boolean mirror) {
        var cubes = CubeListBuilder.create().texOffs(u, v).mirror(mirror)
                .addBox(-width / 2f, y, -2, width, 6, 4, new CubeDeformation(dilation))
                .getCubes().stream().map(c -> c.bake(64, textureHeight)).toList();
        var part = new ModelPart(cubes, new LinkedHashMap<>());
        part.visible = false;
        return part;
    }

    public void apply(PoseMatrices.Bones bones) {
        restore();
        original = parent.storePose();
        skipped = parent.skipDraw;
        scaleX = parent.xScale;
        scaleY = parent.yScale;
        scaleZ = parent.zScale;
        parent.skipDraw = true;
        parent.xScale = parent.yScale = parent.zScale = 1;
        upper.visible = lower.visible = true;
        Vector3f p = bones.origin();
        parent.setPos(16 * p.x, 16 * p.y, 16 * p.z);
        setRotation(parent, bones.upper());
        upper.yScale = 16 * bones.upperLength() / 5;
        lower.setPos(0, 16 * bones.upperLength(), 0);
        setRotation(lower, bones.forearm());
        lower.yScale = 16 * bones.forearmLength() / 5;
    }

    private static void setRotation(ModelPart part, Vector3f angles) {
        part.setRotation(angles.x, angles.y, angles.z);
    }

    public void restore() {
        if (original == null) return;
        upper.visible = lower.visible = false;
        parent.skipDraw = skipped;
        parent.loadPose(original);
        parent.xScale = scaleX;
        parent.yScale = scaleY;
        parent.zScale = scaleZ;
        original = null;
    }
}
