package com.trenchcraft.registry;

import com.trenchcraft.TrenchCraftMod;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public class ModSounds {
    public static final SoundEvent SMLE_FIRE = registerSound("smle_fire");
    public static final SoundEvent MP18_FIRE = registerSound("mp18_fire");
    public static final SoundEvent M1911_FIRE = registerSound("m1911_fire");
    public static final SoundEvent RELOAD = registerSound("reload");
    public static final SoundEvent EMPTY_CLICK = registerSound("empty_click");

    private static SoundEvent registerSound(String name) {
        Identifier id = TrenchCraftMod.id(name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    public static void register() {
        // Static initializer handles registration
    }
}
