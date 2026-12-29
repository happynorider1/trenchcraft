package com.trenchcraft.registry;

import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/**
 * Resolves verified vanilla SoundEvent IDs directly so gunshots, bolts, reloads,
 * empty clicks, and hit confirms are 100% audible without missing .ogg files.
 */
public class ModSounds {
    public static SoundEvent vanilla(String path) {
        return SoundEvent.of(Identifier.of("minecraft", path));
    }

    public static final SoundEvent EXPLODE = vanilla("entity.generic.explode");
    public static final SoundEvent FIREWORK_BLAST = vanilla("entity.firework_rocket.blast");
    public static final SoundEvent FIREWORK_LARGE = vanilla("entity.firework_rocket.large_blast");
    public static final SoundEvent FLINT_SNAP = vanilla("item.flintandsteel.use");
    public static final SoundEvent IRON_TRAPDOOR_OPEN = vanilla("block.iron_trapdoor.open");
    public static final SoundEvent IRON_TRAPDOOR_CLOSE = vanilla("block.iron_trapdoor.close");
    public static final SoundEvent LEVER_CLICK = vanilla("block.lever.click");
    public static final SoundEvent CROSSBOW_START = vanilla("item.crossbow.loading_start");
    public static final SoundEvent CROSSBOW_END = vanilla("item.crossbow.loading_end");
    public static final SoundEvent EMPTY_CLICK = vanilla("block.dispenser.fail");
    public static final SoundEvent HIT_CONFIRM = vanilla("entity.arrow.hit_player");
    public static final SoundEvent HEADSHOT_DING = vanilla("entity.experience_orb.pickup");

    public static void register() {
        // Uses built-in vanilla sound identifiers
    }
}
