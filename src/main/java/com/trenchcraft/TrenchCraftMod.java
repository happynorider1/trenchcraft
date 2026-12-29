package com.trenchcraft;

import com.trenchcraft.item.FirearmItem;
import com.trenchcraft.network.ModNetworking;
import com.trenchcraft.registry.ModItems;
import com.trenchcraft.registry.ModSounds;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.util.ActionResult;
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
        ModItems.register();
        ModNetworking.registerPayloads();
        ModNetworking.registerServerReceivers();

        // Prevent vanilla block-placing / chest-opening / block-breaking / melee swings while holding a firearm
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (player.getStackInHand(hand).getItem() instanceof FirearmItem) {
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (player.getStackInHand(hand).getItem() instanceof FirearmItem) {
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
            if (player.getStackInHand(hand).getItem() instanceof FirearmItem) {
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (player.getStackInHand(hand).getItem() instanceof FirearmItem) {
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });

        LOGGER.info("TrenchCraft BF1 Firearms v2.0 loaded (3D sculpted models + animations + hitscan).");
    }
}
