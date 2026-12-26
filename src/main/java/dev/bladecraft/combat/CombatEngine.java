package dev.bladecraft.combat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Assesses confirmed contacts; vanilla's server remains authoritative for actual attack damage. */
public final class CombatEngine {
    public enum Severity { MINOR, SERIOUS, CRITICAL }
    public enum TargetAffinity { GENERAL, UNDEAD, ARTHROPOD }
    public record Assessment(double score, Severity severity, boolean eligible) {}

    /** Extension point for enchantment-specific impact estimates without changing contact detection. */
    @FunctionalInterface
    public interface EnchantmentModifier {
        double modify(ItemStack weapon, Entity target, double currentScore);
    }

    private final List<EnchantmentModifier> enchantmentModifiers = new CopyOnWriteArrayList<>();

    public void addEnchantmentModifier(EnchantmentModifier modifier) {
        enchantmentModifiers.add(modifier);
    }

    public Assessment assess(ItemStack weapon, Entity target, double speed, Vec3 movement, Vec3 bladeAxis) {
        double baseDamage = weapon.getItem() instanceof TieredItem tiered
                ? 1.0 + tiered.getTier().getAttackDamageBonus() : 1.0;
        double enchantmentDamage = 0;
        if (target instanceof LivingEntity) {
            var enchantments = target.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            var applied = weapon.getEnchantments();
            TargetAffinity affinity = target.getType().is(EntityTypeTags.UNDEAD) ? TargetAffinity.UNDEAD
                    : target.getType().is(EntityTypeTags.ARTHROPOD) ? TargetAffinity.ARTHROPOD : TargetAffinity.GENERAL;
            enchantmentDamage = vanillaDamageBonus(
                    applied.getLevel(enchantments.getOrThrow(Enchantments.SHARPNESS)),
                    applied.getLevel(enchantments.getOrThrow(Enchantments.SMITE)),
                    applied.getLevel(enchantments.getOrThrow(Enchantments.BANE_OF_ARTHROPODS)),
                    affinity);
        }
        double alignment = angleFactor(movement, bladeAxis);
        double score = score(speed, alignment, baseDamage + enchantmentDamage, 1.0);
        for (EnchantmentModifier modifier : enchantmentModifiers) {
            double adjusted = modifier.modify(weapon, target, score);
            if (Double.isFinite(adjusted)) score = Math.max(0, adjusted);
        }
        Severity severity = severityFor(score);
        return new Assessment(score, severity, speed >= .45 && score >= .35);
    }

    /** Sends a normal vanilla attack so the integrated server applies armor and enchantment rules. */
    public boolean applyVanillaAttack(Minecraft client, Entity target) {
        if (client.getConnection() == null || client.player == null) return false;
        client.getConnection().send(ServerboundInteractPacket.createAttackPacket(target, client.player.isShiftKeyDown()));
        return true;
    }

    public static double angleFactor(Vec3 movement, Vec3 bladeAxis) {
        double speed = movement.length();
        double axisLength = bladeAxis.length();
        if (speed < 1e-9 || axisLength < 1e-9) return .55;
        double parallel = Math.max(-1, Math.min(1, movement.dot(bladeAxis) / (speed * axisLength)));
        return .55 + .45 * Math.sqrt(Math.max(0, 1 - parallel * parallel));
    }

    public static double score(double speed, double alignment, double baseDamage, double enchantmentMultiplier) {
        if (!Double.isFinite(speed) || !Double.isFinite(alignment) || !Double.isFinite(baseDamage)
                || !Double.isFinite(enchantmentMultiplier)) return 0;
        return Math.max(0, speed) * Math.max(.55, Math.min(1, alignment))
                * (.85 + Math.max(0, baseDamage) * .08) * Math.max(0, enchantmentMultiplier);
    }

    public static Severity severityFor(double score) {
        return score >= 3.2 ? Severity.CRITICAL : score >= 1.2 ? Severity.SERIOUS : Severity.MINOR;
    }

    public static double vanillaDamageBonus(int sharpness, int smite, int baneOfArthropods, TargetAffinity targetType) {
        double damage = sharpness > 0 ? .5 * sharpness + .5 : 0;
        if (targetType == TargetAffinity.UNDEAD) damage += 2.5 * smite;
        if (targetType == TargetAffinity.ARTHROPOD) damage += 2.5 * baneOfArthropods;
        return damage;
    }
}
