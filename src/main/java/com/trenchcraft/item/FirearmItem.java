package com.trenchcraft.item;

import com.trenchcraft.network.ModNetworking;
import com.trenchcraft.registry.ModSounds;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.List;
import java.util.Optional;

public class FirearmItem extends Item {
    public record FirearmSpec(
            String id,
            String displayName,
            float damage,
            int cooldownTicks,
            int magSize,
            int reloadTicks,
            float spreadDegrees,
            float recoilPitch,
            int armorPiercing,
            float maxRange,
            boolean fullAuto,
            Item ammoItem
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

    public int getAmmo(ItemStack stack) {
        NbtComponent customData = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (customData == null) return spec.magSize();
        NbtCompound nbt = customData.copyNbt();
        return nbt.contains(AMMO_KEY) ? nbt.getInt(AMMO_KEY) : spec.magSize();
    }

    public void setAmmo(ItemStack stack, int ammo) {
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

    // Suppress vanilla re-equip bob whenever magazine ammo updates in item NBT
    @Override
    public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
        return false;
    }

    // Prevent breaking blocks when holding Left-Click to ADS
    @Override
    public boolean canMine(BlockState state, World world, BlockPos pos, PlayerEntity miner) {
        return false;
    }

    // Suppress vanilla right-click arm swing / block-place poke animation (handled via C2S packet)
    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity player, Hand hand) {
        return TypedActionResult.pass(player.getStackInHand(hand));
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        return ActionResult.PASS;
    }

    private static Vec3d directionFromAngles(float yawDeg, float pitchDeg) {
        float pitchRad = pitchDeg * MathHelper.RADIANS_PER_DEGREE;
        float yawRad = -yawDeg * MathHelper.RADIANS_PER_DEGREE;
        float cosYaw = MathHelper.cos(yawRad);
        float sinYaw = MathHelper.sin(yawRad);
        float cosPitch = MathHelper.cos(pitchRad);
        float sinPitch = MathHelper.sin(pitchRad);
        return new Vec3d(sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch).normalize();
    }

    public void reloadServer(ServerPlayerEntity player, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        if (player.getItemCooldownManager().isCoolingDown(this)) return;
        int ammo = getAmmo(stack);
        int needed = spec.magSize() - ammo;
        if (needed <= 0) return;

        int loaded = consumeInventoryAmmo(player, needed);
        ServerWorld world = player.getServerWorld();
        if (loaded <= 0) {
            world.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.EMPTY_CLICK, SoundCategory.PLAYERS, 0.8f, 1.35f);
            ServerPlayNetworking.send(player, new ModNetworking.ShotFeedbackPayload(
                    spec.id(), false, true, ammo, spec.magSize(), 0, false, false, 0f, 0f
            ));
            player.sendMessage(Text.literal("§c背包里没有对应弹药！"), true);
            return;
        }

        int newAmmo = ammo + loaded;
        setAmmo(stack, newAmmo);
        player.getItemCooldownManager().set(this, spec.reloadTicks());
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.CROSSBOW_START, SoundCategory.PLAYERS, 0.9f, 1.15f);
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.IRON_TRAPDOOR_CLOSE, SoundCategory.PLAYERS, 0.65f, 1.55f);

        ServerPlayNetworking.send(player, new ModNetworking.ShotFeedbackPayload(
                spec.id(), true, false, newAmmo, spec.magSize(), spec.reloadTicks(), false, false, 0f, 0f
        ));
    }

    public void fireServer(ServerPlayerEntity player, Hand hand, float yaw, float pitch, boolean isAiming) {
        ItemStack stack = player.getStackInHand(hand);
        if (player.getItemCooldownManager().isCoolingDown(this)) return;

        ServerWorld world = player.getServerWorld();
        int ammo = getAmmo(stack);

        // Magazine empty -> metallic click & tell player to press R
        if (ammo <= 0) {
            world.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.EMPTY_CLICK, SoundCategory.PLAYERS, 0.85f, 1.45f);
            player.getItemCooldownManager().set(this, 6);
            ServerPlayNetworking.send(player, new ModNetworking.ShotFeedbackPayload(
                    spec.id(), false, true, 0, spec.magSize(), 0, false, false, 0f, 0f
            ));
            player.sendMessage(Text.literal("§e弹匣已空！按 §fR §e键换弹"), true);
            return;
        }

        // Always consume magazine round (in both Survival and Creative so mag visibly empties & reloads!)
        int newAmmo = ammo - 1;
        setAmmo(stack, newAmmo);
        player.getItemCooldownManager().set(this, spec.cooldownTicks());

        if (!player.getAbilities().creativeMode) {
            stack.damage(1, player, hand == Hand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        }

        // Spread tightened heavily when aiming down sights (ADS)
        float spread = spec.spreadDegrees() * (isAiming ? 0.22f : 1.0f);
        float spreadYaw = (world.random.nextFloat() - 0.5f) * 2.0f * spread;
        float spreadPitch = (world.random.nextFloat() - 0.5f) * 2.0f * spread;
        Vec3d look = directionFromAngles(yaw + spreadYaw, MathHelper.clamp(pitch + spreadPitch, -90f, 90f));
        Vec3d eyePos = player.getEyePos();
        Vec3d maxEnd = eyePos.add(look.multiply(spec.maxRange()));

        // Raycast blocks first
        BlockHitResult blockHit = world.raycast(new RaycastContext(
                eyePos, maxEnd, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player
        ));
        Vec3d hitPos = blockHit.getType() != HitResult.Type.MISS ? blockHit.getPos() : maxEnd;
        double closestDistSq = eyePos.squaredDistanceTo(hitPos);

        // Raycast living entities along segment with crisp generous hitbox expansion
        Entity hitEntity = null;
        Box searchBox = new Box(eyePos, hitPos).expand(0.6);
        List<Entity> candidates = world.getOtherEntities(player, searchBox,
                e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator());

        for (Entity candidate : candidates) {
            Box box = candidate.getBoundingBox().expand(0.28);
            Optional<Vec3d> rayOpt = box.raycast(eyePos, hitPos);
            if (rayOpt.isPresent()) {
                Vec3d candidateHit = rayOpt.get();
                double dSq = eyePos.squaredDistanceTo(candidateHit);
                if (dSq < closestDistSq) {
                    closestDistSq = dSq;
                    hitPos = candidateHit;
                    hitEntity = candidate;
                }
            } else if (box.contains(eyePos)) {
                hitPos = eyePos.add(look.multiply(0.5));
                hitEntity = candidate;
                closestDistSq = 0.25;
                break;
            }
        }

        // Visual muzzle offset (matches first-person gun barrel nicely)
        Vec3d right = look.crossProduct(new Vec3d(0, 1, 0));
        if (right.lengthSquared() < 1e-4) right = new Vec3d(1, 0, 0);
        else right = right.normalize();
        Vec3d muzzle = eyePos.add(look.multiply(1.15)).add(right.multiply(isAiming ? 0.0 : 0.22)).add(0, isAiming ? -0.05 : -0.14, 0);

        // Muzzle blast particles
        world.spawnParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 2, 0.03, 0.03, 0.03, 0.01);
        world.spawnParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 5, 0.06, 0.06, 0.06, 0.03);
        world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, muzzle.x, muzzle.y, muzzle.z, 1, 0.04, 0.04, 0.04, 0.015);

        // Visible golden bullet tracer streak along trajectory
        double travelDist = muzzle.distanceTo(hitPos);
        int steps = Math.min(36, Math.max(2, (int) (travelDist / 2.0)));
        Vec3d delta = hitPos.subtract(muzzle);
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / (steps + 1);
            Vec3d p = muzzle.add(delta.multiply(t));
            world.spawnParticles(ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            if (i % 3 == 0) {
                world.spawnParticles(ParticleTypes.WAX_ON, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
        }

        // Layered realistic gun sounds per weapon
        float pitchJitter = 0.94f + world.random.nextFloat() * 0.12f;
        switch (spec.id()) {
            case "smle_mkiii" -> {
                world.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.EXPLODE, SoundCategory.PLAYERS, 1.15f, 1.48f * pitchJitter);
                world.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.FIREWORK_BLAST, SoundCategory.PLAYERS, 1.0f, 0.85f * pitchJitter);
                world.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.IRON_TRAPDOOR_OPEN, SoundCategory.PLAYERS, 0.55f, 1.35f);
            }
            case "mp18_trench" -> {
                world.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.FIREWORK_BLAST, SoundCategory.PLAYERS, 1.05f, 1.58f * pitchJitter);
                world.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.FLINT_SNAP, SoundCategory.PLAYERS, 0.7f, 0.82f * pitchJitter);
            }
            default -> {
                world.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.FIREWORK_LARGE, SoundCategory.PLAYERS, 1.0f, 1.32f * pitchJitter);
                world.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.LEVER_CLICK, SoundCategory.PLAYERS, 0.75f, 1.45f);
            }
        }

        boolean didHit = false;
        boolean headshot = false;
        float finalDmg = 0f;

        if (hitEntity instanceof LivingEntity living) {
            didHit = true;
            headshot = hitPos.y >= living.getY() + living.getHeight() * 0.72;
            finalDmg = (spec.damage() + spec.armorPiercing() * 1.25f) * (headshot ? 1.8f : 1.0f);

            // Bypass Minecraft's half-second invulnerability window so MP18 rapid-fire registers every shot
            living.timeUntilRegen = 0;
            living.damage(player.getDamageSources().playerAttack(player), finalDmg);

            Vec3d kb = look.multiply(spec.id().equals("smle_mkiii") ? 0.35 : 0.16);
            living.addVelocity(kb.x, 0.08, kb.z);
            living.velocityModified = true;

            world.spawnParticles(ParticleTypes.CRIT, hitPos.x, hitPos.y, hitPos.z, headshot ? 14 : 6, 0.14, 0.14, 0.14, 0.14);
            if (headshot) {
                world.spawnParticles(ParticleTypes.DAMAGE_INDICATOR, hitPos.x, hitPos.y + 0.1, hitPos.z, 5, 0.12, 0.12, 0.12, 0.06);
                world.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.HEADSHOT_DING, SoundCategory.PLAYERS, 0.75f, 1.85f);
            } else {
                world.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.HIT_CONFIRM, SoundCategory.PLAYERS, 0.65f, 1.15f);
            }
        } else if (blockHit.getType() != HitResult.Type.MISS) {
            BlockPos bp = blockHit.getBlockPos();
            BlockState bs = world.getBlockState(bp);
            if (!bs.isAir()) {
                world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, bs),
                        hitPos.x, hitPos.y, hitPos.z, 10, 0.08, 0.08, 0.08, 0.15);
            }
            world.spawnParticles(ParticleTypes.SMOKE, hitPos.x, hitPos.y, hitPos.z, 4, 0.05, 0.05, 0.05, 0.02);
            world.spawnParticles(ParticleTypes.CRIT, hitPos.x, hitPos.y, hitPos.z, 3, 0.05, 0.05, 0.05, 0.08);
        }

        ServerPlayNetworking.send(player, new ModNetworking.ShotFeedbackPayload(
                spec.id(), false, false, newAmmo, spec.magSize(), 0, didHit, headshot, finalDmg, spec.recoilPitch()
        ));
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.trenchcraft.ammo", getAmmo(stack), spec.magSize()).formatted(Formatting.GOLD));
        tooltip.add(Text.translatable("tooltip.trenchcraft.damage", String.format("%.1f", spec.damage())).formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.trenchcraft.reload_hint").formatted(Formatting.DARK_GRAY));
    }
}
