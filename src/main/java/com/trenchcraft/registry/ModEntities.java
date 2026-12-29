package com.trenchcraft.registry;

import com.trenchcraft.TrenchCraftMod;
import com.trenchcraft.entity.BulletEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public class ModEntities {
    public static final EntityType<BulletEntity> BULLET = Registry.register(
            Registries.ENTITY_TYPE,
            TrenchCraftMod.id("bullet"),
            EntityType.Builder.<BulletEntity>create(BulletEntity::new, SpawnGroup.MISC)
                    .dimensions(0.18f, 0.18f)
                    .maxTrackingRange(96)
                    .trackingTickInterval(2)
                    .build()
    );

    public static void register() {
        // Static initializer handles registration
    }
}
