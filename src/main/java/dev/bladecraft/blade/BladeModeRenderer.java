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
        double sinceExecution = BladeModeClient.secondsSinceExecution();
        if (!BladeModeClient.planning() && sinceExecution >= FLASH_SECONDS) return;
        Matrix4f matrix = graphics.pose().last().pose();
        VertexConsumer out = graphics.bufferSource().getBuffer(RenderType.guiOverlay());
        float unit = graphics.guiHeight() / 270f;
        float w = graphics.guiWidth(), h = graphics.guiHeight();
        if (!BladeModeClient.planning()) {
            // Cuts are being performed: a red flash that dies away.
            float left = (float) (1 - sinceExecution / FLASH_SECONDS);
            edges(out, matrix, w, h, argb(left * .7f, 0xFF1020));
            rect(out, matrix, 0, 0, w, h, argb(left * .25f, 0xFF3040));
            graphics.flush();
            return;
        }
        screen(out, matrix, w, h, BladeModeClient.secondsPlanning());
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

    private static final double FLASH_SECONDS = .35;

    /** Slowed-time look: cold dimming, red edges, scanlines, a sweeping line and an entry flash. */
    private static void screen(VertexConsumer out, Matrix4f m, float w, float h, double seconds) {
        float in = (float) Math.min(1, seconds / .25);
        rect(out, m, 0, 0, w, h, argb(.32f * in, 0x041028));
        edges(out, m, w, h, argb((float) (.5 + .08 * Math.sin(seconds * 4)) * in, 0xC00820));
        for (float y = 0; y < h; y += 4) rect(out, m, 0, y, w, y + 1, argb(.07f * in, 0x80C0FF));
        float sweep = (float) (seconds * .35 % 1) * h;
        rect(out, m, 0, sweep, w, sweep + 2, argb(.18f * in, 0x60D0FF));
        if (seconds < .15) rect(out, m, 0, 0, w, h, argb((float) (.5 * (1 - seconds / .15)), 0xDDEEFF));
    }

    private static int argb(float alpha, int rgb) {
        return (int) (Math.clamp(alpha, 0, 1) * 255) << 24 | rgb;
    }

    /** Four bands fading from {@code color} at the screen border to nothing inside. */
    private static void edges(VertexConsumer out, Matrix4f m, float w, float h, int color) {
        float d = h * .28f;
        int clear = color & 0xFFFFFF;
        gradient(out, m, 0, 0, w, d, color, clear, clear, color);
        gradient(out, m, 0, h - d, w, h, clear, color, color, clear);
        gradient(out, m, 0, 0, d, h, color, color, clear, clear);
        gradient(out, m, w - d, 0, w, h, clear, clear, color, color);
    }

    private static void rect(VertexConsumer out, Matrix4f m, float x1, float y1, float x2, float y2, int color) {
        gradient(out, m, x1, y1, x2, y2, color, color, color, color);
    }

    /** Colours go top-left, bottom-left, bottom-right, top-right. */
    private static void gradient(VertexConsumer out, Matrix4f m, float x1, float y1, float x2, float y2,
                                 int tl, int bl, int br, int tr) {
        vertex(out, m, x1, y1, tl);
        vertex(out, m, x1, y2, bl);
        vertex(out, m, x2, y2, br);
        vertex(out, m, x2, y1, tr);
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
