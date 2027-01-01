package dev.bladecraft.combat;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BladeAttacksTest {
    @Test
    void onlyTheAnnouncedAttackIsABladeAttack() {
        UUID player = UUID.randomUUID();
        BladeAttacks.begin(player, 7);
        assertFalse(BladeAttacks.running(), "an ordinary attack keeps its knockback");
        BladeAttacks.announce(player, 7);
        BladeAttacks.begin(player, 8);
        assertFalse(BladeAttacks.running(), "another mob");
        BladeAttacks.begin(player, 7);
        assertTrue(BladeAttacks.running());
        BladeAttacks.end();
        assertFalse(BladeAttacks.running(), "explosions and other mobs push as before");
        BladeAttacks.begin(player, 7);
        assertFalse(BladeAttacks.running(), "one announcement, one attack");
    }

    @Test
    void flashEndsEarlyOnlyAfterABladeHit() {
        assertFalse(BladeAttacks.flashOver(50, 100, 5, 10));
        BladeAttacks.flash(50, 100);
        assertFalse(BladeAttacks.flashOver(50, 101, 9, 10));
        assertTrue(BladeAttacks.flashOver(50, 104, 6, 10));
        assertFalse(BladeAttacks.flashOver(50, 200, 6, 10), "a later hit from something else");
    }
}
