package dev.bladecraft.combat;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/** Small in-game state indicator for reproducible Test Lab sessions. */
public final class ClientHud {
    private ClientHud() {}
    public static void register() {
        HudRenderCallback.EVENT.register((graphics, tickCounter) -> {
            SwordDynamics sword = CombatInput.current();
            if (sword == null || (!sword.isControlled() && CombatInput.currentBladeMode() == BladeMode.Phase.READY)) return;
            Minecraft mc = Minecraft.getInstance();
            CombatEngine.Assessment assessment = CombatInput.lastAssessment();
            int color = assessment.eligible() ? BladeMode.severityColor(assessment.score()) : 0xEEEEEE;
            graphics.fill(6, 6, 10, 10, color);
            String grip = sword.grip() == Grip.ONE_HANDED ? "1H" : "2H";
            String impact = assessment.eligible() ? assessment.severity().name() : "—";
            BladeMode.Phase phase = CombatInput.currentBladeMode();
            String mode = phase == BladeMode.Phase.PLANNING
                    ? String.format(java.util.Locale.ROOT, "PLANNING %.1fs / %d", CombatInput.bladePlanningTicksRemaining() / 20.0,
                    CombatInput.bladePoseCount()) : phase.name();
            graphics.drawString(mc.font, "BladeCraft " + grip + "  " + mode + "  " + impact,
                    14, 6, 0xFFFFFF, true);
        });
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (CombatInput.currentBladeMode() == BladeMode.Phase.READY) return;
            java.util.List<Vec3> path = CombatInput.previewWorldPath();
            if (path.size() < 2 || context.consumers() == null || context.matrixStack() == null) return;
            net.minecraft.world.phys.Vec3 camera = context.camera().getPosition();
            PoseStack stack = context.matrixStack();
            var matrix = stack.last().pose();
            VertexConsumer lines = context.consumers().getBuffer(RenderType.lines());
            for (int i = 1; i < path.size(); i++) {
                Vec3 from = path.get(i - 1), to = path.get(i);
                int rgb = BladeMode.severityColor(to.subtract(from).length() * 20);
                int red = (rgb >> 16) & 255, green = (rgb >> 8) & 255, blue = rgb & 255;
                lines.addVertex(matrix, (float) (from.x() - camera.x), (float) (from.y() - camera.y), (float) (from.z() - camera.z))
                        .setColor(red, green, blue, 255).setNormal(0, 1, 0);
                lines.addVertex(matrix, (float) (to.x() - camera.x), (float) (to.y() - camera.y), (float) (to.z() - camera.z))
                        .setColor(red, green, blue, 255).setNormal(0, 1, 0);
            }
        });
    }
}
