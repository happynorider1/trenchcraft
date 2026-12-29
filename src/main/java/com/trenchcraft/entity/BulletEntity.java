package com.trenchcraft.entity;

import com.trenchcraft.registry.ModEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.world.World;

public class BulletEntity extends ThrownItemEntity {
    private float damage = 10.0f;
    private int armorPiercing = 0;
    private int lifeTicks = 0;
    private Item defaultItem = Items.GOLD_NUGGET;

    public BulletEntity(EntityType<? extends ThrownItemEntity> entityType, World world) {
        super(entityType, world);
    }

    public BulletEntity(World world, LivingEntity owner, Item ammoItem) {
        super(ModEntities.BULLET, owner, world);
        this.defaultItem = ammoItem;
    }

    public void setDamage(float damage) {
        this.damage = damage;
    }

    public void setArmorPiercing(int armorPiercing) {
        this.armorPiercing = armorPiercing;
    }

    @Override
    protected Item getDefaultItem() {
        return defaultItem;
    }

    @Override
    protected double getGravity() {
        return 0.015;
    }

    @Override
    public void tick() {
        super.tick();
        if (++lifeTicks > 60) {
            this.discard();
        }
    }

    @Override
    protected void onEntityHit(EntityHitResult entityHitResult) {
        super.onEntityHit(entityHitResult);
        Entity target = entityHitResult.getEntity();
        Entity owner = this.getOwner();
        float finalDamage = damage + (armorPiercing * 1.25f);
        target.damage(this.getDamageSources().thrown(this, owner), finalDamage);
        target.timeUntilRegen = 0;

        if (this.getWorld() instanceof ServerWorld serverWorld) {
            serverWorld.spawnParticles(ParticleTypes.CRIT, getX(), getY(), getZ(), 4, 0.06, 0.06, 0.06, 0.08);
        }
        this.discard();
    }

    @Override
    protected void onBlockHit(BlockHitResult blockHitResult) {
        super.onBlockHit(blockHitResult);
        if (this.getWorld() instanceof ServerWorld serverWorld) {
            serverWorld.spawnParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), 3, 0.05, 0.05, 0.05, 0.02);
        }
        this.discard();
    }
}
