package dev.bladecraft.anatomy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Locale;

/** Shows the player and the log what a confirmed contact touched. */
public final class AnatomyHitProcessor {
    private static final Logger LOGGER = LoggerFactory.getLogger("bladecraft");

    private AnatomyHitProcessor() {}

    /** Where the blade met one part: world point, surface normal and blade movement. */
    public record Impact(Vec3d point, Vec3d normal, Vec3d direction, AnatomyRegion region,
                         AnatomyMaterial material, String part) {}

    /**
     * @param fresh  impacts on parts not yet reported in this swipe
     * @param what   everything the swipe has touched so far, shown to the player together
     * @param voxels voxels the mob has lost in total
     */
    public static void onConfirmedContacts(Entity entity, List<Impact> fresh, String what, int voxels,
                                           ClientLevel level) {
        if (level == null || fresh.isEmpty()) return;
        report(entity, String.format(Locale.ROOT, "%s, voxels %d", what, voxels));
        for (Impact impact : fresh) {
            LOGGER.debug("Impact: {}", impact);
            Vec3d point = impact.point(), normal = impact.normal();
            // A short confirmation effect, not a wound.
            for (int i = 0; i < 4; i++) {
                double spread = (i - 1.5) * 0.035;
                level.addParticle(ParticleTypes.CRIT, point.x(), point.y(), point.z(),
                        normal.x() * 0.12 + spread, normal.y() * 0.12 + 0.025, normal.z() * 0.12 - spread);
            }
        }
    }

    public static void onSevered(Entity entity, AnatomyRegion region, double mass) {
        report(entity, String.format(Locale.ROOT, "SEVERED %s, %.1f kg", region, mass));
    }

    /** The hit came from the entity box because no model surface was captured this frame. */
    public static void onHitboxFallback(Entity entity) {
        report(entity, "HITBOX (no model surface)");
    }

    private static void report(Entity entity, String what) {
        String name = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
        LOGGER.info("Blade contact: {} {}", name, what);
        var player = Minecraft.getInstance().player;
        if (player != null) player.displayClientMessage(Component.literal(name + ": " + what), true);
    }
}
