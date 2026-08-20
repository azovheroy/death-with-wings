package com.tryzub.deathwithwings.entity;

import com.tryzub.deathwithwings.item.Ak47Item;
import com.tryzub.deathwithwings.sound.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

public class AkBulletEntity extends AbstractArrow {
    private int lifeTicks;

    public AkBulletEntity(EntityType<? extends AkBulletEntity> type, Level level) {
        super(type, level);
        pickup = Pickup.DISALLOWED;
    }

    public AkBulletEntity(Level level, LivingEntity owner, double x, double y, double z) {
        super(ModEntities.AK_BULLET.get(), owner, level, ItemStack.EMPTY, null);
        pickup = Pickup.DISALLOWED;
        setPos(x, y, z);
    }

    @Override
    public void tick() {
        super.tick();
        lifeTicks++;
        if (!level().isClientSide && lifeTicks > 80) {
            discard();
            return;
        }

        if (level() instanceof ServerLevel serverLevel && lifeTicks % 2 == 0) {
            serverLevel.sendParticles(ParticleTypes.CRIT,
                    getX(), getY(), getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        Entity target = result.getEntity();
        Entity owner = getOwner();
        Entity attacker = owner != null ? owner : this;
        if (target != owner) {
            float damage = Ak47Item.DAMAGE;
            if (owner instanceof DeserterEntity deserter) {
                damage *= deserter.getAkDamageMultiplier();
            }
            boolean wasAlive = target instanceof LivingEntity livingTarget && livingTarget.isAlive();
            boolean hurt = target.hurt(level().damageSources().mobProjectile(this, attacker instanceof LivingEntity living ? living : null),
                    damage);
            if (hurt && wasAlive && target instanceof LivingEntity livingTarget && !livingTarget.isAlive()
                    && owner instanceof DeserterEntity deserter) {
                deserter.recordHostileKill(livingTarget);
            }
            sendHitSound();
        }
        discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        sendHitSound();
        discard();
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return ModSounds.AK47_HIT.get();
    }

    private void sendHitSound() {
        level().playSound(null, getX(), getY(), getZ(),
                ModSounds.AK47_HIT.get(), SoundSource.PLAYERS, 0.85F,
                1.2F + getRandom().nextFloat() * 0.18F);
    }

    @Override
    protected void tickDespawn() {
        discard();
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        lifeTicks = tag.getInt("LifeTicks");
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("LifeTicks", lifeTicks);
    }
}
