package com.trenchcraft.registry;

import com.trenchcraft.TrenchCraftMod;
import com.trenchcraft.item.FirearmItem;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;

public class ModItems {
    // Ammo items
    public static final Item AMMO_303 = registerItem("ammo_303", new Item(new Item.Settings().maxCount(64)));
    public static final Item AMMO_9MM = registerItem("ammo_9mm", new Item(new Item.Settings().maxCount(64)));
    public static final Item AMMO_45 = registerItem("ammo_45", new Item(new Item.Settings().maxCount(64)));

    // Battlefield 1 Firearms (tuned via TrenchCraft Workbench)
    public static final Item SMLE_MKIII = registerItem("smle_mkiii", new FirearmItem(
            new Item.Settings().maxCount(1).maxDamage(450),
            new FirearmItem.FirearmSpec(
                    "smle_mkiii",
                    "SMLE MKIII",
                    18.0f,
                    23,
                    10,
                    52,
                    0.50f,
                    1.00f,
                    2,
                    120.0f,
                    false,
                    AMMO_303
            )
    ));

    public static final Item MP18_TRENCH = registerItem("mp18_trench", new FirearmItem(
            new Item.Settings().maxCount(1).maxDamage(640),
            new FirearmItem.FirearmSpec(
                    "mp18_trench",
                    "MP18 战壕",
                    7.0f,
                    2,
                    32,
                    46,
                    2.40f,
                    0.42f,
                    0,
                    68.0f,
                    true,
                    AMMO_9MM
            )
    ));

    public static final Item M1911 = registerItem("m1911", new FirearmItem(
            new Item.Settings().maxCount(1).maxDamage(360),
            new FirearmItem.FirearmSpec(
                    "m1911",
                    "M1911",
                    9.0f,
                    4,
                    8,
                    28,
                    1.20f,
                    0.75f,
                    1,
                    52.0f,
                    false,
                    AMMO_45
            )
    ));

    public static final ItemGroup TRENCHCRAFT_GROUP = Registry.register(
            Registries.ITEM_GROUP,
            TrenchCraftMod.id("armory"),
            FabricItemGroup.builder()
                    .displayName(Text.translatable("itemGroup.trenchcraft.armory"))
                    .icon(() -> new ItemStack(SMLE_MKIII))
                    .entries((ctx, entries) -> {
                        entries.add(SMLE_MKIII);
                        entries.add(MP18_TRENCH);
                        entries.add(M1911);
                        entries.add(AMMO_303);
                        entries.add(AMMO_9MM);
                        entries.add(AMMO_45);
                    })
                    .build()
    );

    private static Item registerItem(String name, Item item) {
        return Registry.register(Registries.ITEM, TrenchCraftMod.id(name), item);
    }

    public static void register() {
        // Static initializer handles registration
    }
}
