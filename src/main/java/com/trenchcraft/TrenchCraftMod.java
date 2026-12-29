package com.trenchcraft;

import com.trenchcraft.registry.ModEntities;
import com.trenchcraft.registry.ModItems;
import com.trenchcraft.registry.ModSounds;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TrenchCraftMod implements ModInitializer {
    public static final String MOD_ID = "trenchcraft";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModSounds.register();
        ModEntities.register();
        ModItems.register();
        LOGGER.info("TrenchCraft BF1 Firearms loaded (SMLE MKIII, MP18 Trench, M1911).");
    }
}
