package dev.bladecraft;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.bladecraft.combat.CombatInput;
import net.minecraft.client.Minecraft;

public final class BladeCraftClient implements ClientModInitializer {
    public static final String MOD_ID = "bladecraft";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        LOGGER.info("BladeCraft client initialized");
        CombatInput.register(Minecraft.getInstance());
    }
}
