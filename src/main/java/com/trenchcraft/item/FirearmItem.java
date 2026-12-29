package com.trenchcraft.item;

import com.trenchcraft.entity.BulletEntity;
import com.trenchcraft.registry.ModSounds;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

public class FirearmItem extends Item {
    public record FirearmSpec(
            float damage,
            int cooldownTicks,
            int magSize,
            int reloadTicks,
            float velocity,
            float spreadDegrees,
            float recoilPitch,
            int armorPiercing,
            Item ammoItem,
            SoundEvent fireSound
    ) {}

    private static final String AMMO_KEY = "TrenchAmmo";
    private final FirearmSpec spec;

    public FirearmItem(Settings settings, FirearmSpec spec) {
        super(settings);
        this.spec = spec;
    }

    public FirearmSpec getSpec() {
        return spec;
    }

    private int getAmmo(ItemStack stack) {
        NbtComponent customData = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (customData == null) return spec.magSize();
        NbtCompound nbt = customData.copyNbt();
        return nbt.contains(AMMO_KEY) ? nbt.getInt(AMMO_KEY) : spec.magSize();
    }

    private void setAmmo(ItemStack stack, int ammo) {
        NbtComponent customData = stack.get(DataComponentTypes.CUSTOM_DATA);
        NbtCompound nbt = customData != null ? customData.copyNbt() : new NbtCompound();
        nbt.putInt(AMMO_KEY, Math.max(0, Math.min(spec.magSize(), ammo)));
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
    }

    private int consumeInventoryAmmo(PlayerEntity player, int needed) {
        if (player.getAbilities().creativeMode) return needed;
        int taken = 0;
        for (int i = 0; i < player.getInventory().size() && taken < needed; i++) {
            ItemStack inv = player.getInventory().getStack(i);
            if (inv.isOf(spec.ammoItem())) {
                int remove = Math.min(needed - taken, inv.getCount());
                inv.decrement(remove);
                taken += remove;
            }
        }
        return taken;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        if (player.getItemCooldownManager().isCoolingDown(this)) {
            return TypedActionResult.fail(stack);
        }

        int ammo = getAmmo(stack);
        if (player.isSneaking() || ammo <= 0) {
            int needed = spec.magSize() - ammo;
            if (needed > 0) {
                int loaded = consumeInventoryAmmo(player, needed);
                if (loaded > 0) {
                    setAmmo(stack, ammo + loaded);
                    player.getItemCooldownManager().set(this, spec.reloadTicks());
                    world.playSound(null, player.getX(), player.getY(), player.getZ(),
                            ModSounds.RELOAD, SoundCategory.PLAYERS, 0.9f, 1.0f);
                    return TypedActionResult.success(stack);
                } else {
                    world.playSound(null, player.getX(), player.getY(), player.getZ(),
                            ModSounds.EMPTY_CLICK, SoundCategory.PLAYERS, 0.7f, 1.0f);
                    return TypedActionResult.fail(stack);
                }
            }
        }

        if (!world.isClient && world instanceof ServerWorld serverWorld) {
            BulletEntity bullet = new BulletEntity(world, player, spec.ammoItem());
            bullet.setDamage(spec.damage());
            bullet.setArmorPiercing(spec.armorPiercing());
            bullet.setVelocity(player, player.getPitch(), player.getYaw(), 0.0f, spec.velocity(), spec.spreadDegrees());
            world.spawnEntity(bullet);

            Vec3d look = player.getRotationVec(1.0f);
            Vec3d muzzle = player.getEyePos().add(look.multiply(1.1));
            serverWorld.spawnParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y - 0.1, muzzle.z, 3, 0.04, 0.04, 0.04, 0.02);
            serverWorld.spawnParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y - 0.1, muzzle.z, 1, 0.02, 0.02, 0.02, 0.01);

            stack.damage(1, player, hand == Hand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        }

        player.setPitch(player.getPitch() - spec.recoilPitch() * 1.4f);
        setAmmo(stack, ammo - 1);
        player.getItemCooldownManager().set(this, spec.cooldownTicks());
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
                spec.fireSound(), SoundCategory.PLAYERS, 1.15f, 0.95f + world.random.nextFloat() * 0.1f);

        return TypedActionResult.consume(stack);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.trenchcraft.ammo", getAmmo(stack), spec.magSize()).formatted(Formatting.GOLD));
        tooltip.add(Text.translatable("tooltip.trenchcraft.damage", String.format("%.1f", spec.damage())).formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.trenchcraft.reload_hint").formatted(Formatting.DARK_GRAY));
    }
}
