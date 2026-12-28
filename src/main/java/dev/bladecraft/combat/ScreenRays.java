package dev.bladecraft.combat;

import dev.bladecraft.mixin.GameRendererInvoker;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The world direction under a point of the screen, in GUI-scaled pixels. */
public final class ScreenRays {
    private ScreenRays() {}

    public static Vec3 direction(Minecraft minecraft, double x, double y) {
        Camera camera = minecraft.gameRenderer.getMainCamera();
        double fov = ((GameRendererInvoker) minecraft.gameRenderer).bladecraft$getFov(camera, 1, true);
        double tan = Math.tan(Math.toRadians(fov) / 2);
        double aspect = (double) minecraft.getWindow().getWidth() / minecraft.getWindow().getHeight();
        double nx = x / minecraft.getWindow().getGuiScaledWidth() * 2 - 1;
        double ny = 1 - y / minecraft.getWindow().getGuiScaledHeight() * 2;
        Vector3f d = camera.rotation().transform(new Vector3f((float) (nx * tan * aspect), (float) (ny * tan), -1));
        return new Vec3(d.x, d.y, d.z).normalize();
    }
}
