package dev.bladecraft.combat;

import dev.bladecraft.mixin.LivingEntityAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Contact and damage rules shared by the live blade and Blade Mode. */
public final class CombatEngine {
    private CombatEngine() {}

    public static boolean isTarget(Entity entity) {
        return entity instanceof LivingEntity && entity.isAlive() && entity.isAttackable() && !entity.isSpectator();
    }

    /** The end of the line a to b: shortened to the first solid block it meets. */
    public static Vec3 stopAtWall(Level level, Entity viewer, Vec3 a, Vec3 b) {
        HitResult hit = level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));
        return hit.getType() == HitResult.Type.MISS ? b : hit.getLocation();
    }

    /** A live cut: the ordinary vanilla attack packet, so it also works on servers. */
    public static void attack(Minecraft minecraft, Entity target) {
        BladeAttacks.announce(minecraft.player.getUUID(), target.getId());
        minecraft.gameMode.attack(minecraft.player, target);
        minecraft.player.swing(InteractionHand.MAIN_HAND);
    }

    /**
     * A planned cut on the integrated server. Planned cuts follow each other faster than the
     * sword cooldown and the target's immunity window, so both are reset; damage,
     * enchantments and durability are still the vanilla attack; knockback is removed.
     */
    public static void executePlanned(IntegratedServer server, UUID playerId, int targetId) {
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(playerId);
            if (player == null) return;
            Entity target = player.serverLevel().getEntity(targetId);
            if (target == null || !isTarget(target)) return;
            double reach = player.entityInteractionRange() + 1;
            if (target.getBoundingBox().distanceToSqr(player.getEyePosition()) > reach * reach) return;
            target.invulnerableTime = 0;
            ((LivingEntityAccessor) player).bladecraft$setAttackStrengthTicker(100);
            BladeAttacks.announce(playerId, targetId);
            player.attack(target);
        });
    }
}
