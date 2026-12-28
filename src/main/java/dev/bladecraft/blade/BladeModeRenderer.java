package dev.bladecraft.blade;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

import java.util.List;

/** Straight glowing cuts: white core, coloured glow, square corner nodes and needle tails. */
public final class BladeModeRenderer {
    private BladeModeRenderer() {}

    public static void render(GuiGraphics graphics) {
        if (!BladeModeClient.planning()) return;
        Matrix4f matrix = graphics.pose().last().pose();
        VertexConsumer out = graphics.bufferSource().getBuffer(RenderType.guiOverlay());
        float unit = graphics.guiHeight() / 270f;
        List<BladeModeClient.Segment> segments = BladeModeClient.segments();
        for (int i = 0; i < segments.size(); i++) {
            BladeModeClient.Segment s = segments.get(i);
            int glow = color(s.severity());
            boolean first = i == 0 || segments.get(i - 1).drag != s.drag;
            boolean last = i == segments.size() - 1 || segments.get(i + 1).drag != s.drag;
            line(out, matrix, s.from, s.to, unit, unit, glow);
            if (first) line(out, matrix, s.from, beyond(s.from, s.to), unit, 0, glow);
            else square(out, matrix, s.from, unit, glow);
            if (last) line(out, matrix, s.to, beyond(s.to, s.from), unit, 0, glow);
        }
        SlashShape.Point corner = BladeModeClient.openCorner(), cursor = BladeModeClient.cursor();
        if (corner != null) line(out, matrix, corner, cursor, unit * .7f, unit * .7f, 0xFF2030);
        square(out, matrix, cursor, unit * .7f, 0xFF2030);
        graphics.flush();
        graphics.drawCenteredString(Minecraft.getInstance().font,
                "BLADE MODE " + segments.size() + "/" + BladeModeClient.MAX_SEGMENTS + "  [R]",
                graphics.guiWidth() / 2, 8, 0xFFFF5050);
    }

    private static int color(Severity severity) {
        return switch (severity) {
            case WHITE -> 0xD0D8FF;
            case YELLOW -> 0xFFC000;
            case RED -> 0xFF1020;
        };
    }

    /** A point past {@code end}, on the line coming from {@code other}. */
    private static SlashShape.Point beyond(SlashShape.Point end, SlashShape.Point other) {
        return new SlashShape.Point(end.x() + (end.x() - other.x()) * .25, end.y() + (end.y() - other.y()) * .25);
    }

    private static void line(VertexConsumer out, Matrix4f matrix, SlashShape.Point a, SlashShape.Point b,
                             float widthA, float widthB, int glow) {
        quad(out, matrix, a, b, widthA * 3.5f, widthB * 3.5f, 0x30000000 | glow);
        quad(out, matrix, a, b, widthA * 1.8f, widthB * 1.8f, 0x90000000 | glow);
        quad(out, matrix, a, b, widthA * .7f, widthB * .7f, 0xFFFFFFFF);
    }

    private static void quad(VertexConsumer out, Matrix4f m, SlashShape.Point a, SlashShape.Point b,
                             float wa, float wb, int argb) {
        double length = a.distanceTo(b);
        if (length < 1e-3) return;
        float nx = (float) (-(b.y() - a.y()) / length), ny = (float) ((b.x() - a.x()) / length);
        vertex(out, m, a.x() - nx * wa, a.y() - ny * wa, argb);
        vertex(out, m, a.x() + nx * wa, a.y() + ny * wa, argb);
        vertex(out, m, b.x() + nx * wb, b.y() + ny * wb, argb);
        vertex(out, m, b.x() - nx * wb, b.y() - ny * wb, argb);
    }

    private static void square(VertexConsumer out, Matrix4f m, SlashShape.Point p, float unit, int glow) {
        float[] sizes = {unit * 4.5f, unit * 2};
        int[] colors = {0x60000000 | glow, 0xFFFFFFFF};
        for (int i = 0; i < 2; i++) {
            float s = sizes[i];
            vertex(out, m, p.x() - s, p.y() - s, colors[i]);
            vertex(out, m, p.x() - s, p.y() + s, colors[i]);
            vertex(out, m, p.x() + s, p.y() + s, colors[i]);
            vertex(out, m, p.x() + s, p.y() - s, colors[i]);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f m, double x, double y, int argb) {
        out.addVertex(m, (float) x, (float) y, 0).setColor(argb);
    }
}
