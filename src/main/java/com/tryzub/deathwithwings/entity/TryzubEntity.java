package com.tryzub.deathwithwings.entity;

import com.tryzub.deathwithwings.damage.ModDamageTypes;
import com.tryzub.deathwithwings.item.ModItems;
import com.tryzub.deathwithwings.sound.ModSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public class TryzubEntity extends AbstractArrow {
    private static final float TRYZUB_DAMAGE = 10.0F;
    private static final double RETURN_ACCELERATION = 0.15D;

    private boolean dealtDamage;
    public int clientSideReturnTickCount;
    private ItemStack pickupItem = ItemStack.EMPTY;

    public TryzubEntity(EntityType<? extends TryzubEntity> type, Level level) {
        super(type, level);
    }

    public TryzubEntity(EntityType<? extends TryzubEntity> type, Level level, LivingEntity owner, ItemStack stack) {
        super(type, owner, level);
        pickupItem = stack.copyWithCount(1);
    }

    public TryzubEntity(EntityType<? extends TryzubEntity> type, Level level, double x, double y, double z, ItemStack stack) {
        super(type, x, y, z, level);
        pickupItem = stack.copyWithCount(1);
    }

    @Override
    public void tick() {
        if (inGroundTime > 4) {
            dealtDamage = true;
        }

        Entity owner = getOwner();
        if ((dealtDamage || isNoPhysics()) && owner != null) {
            if (!isAcceptableReturnOwner(owner)) {
                if (!level().isClientSide && pickup == Pickup.ALLOWED) {
                    spawnAtLocation(getPickupItem(), 0.1F);
                }
                discard();
            } else {
                setNoPhysics(true);
                Vec3 toOwner = owner.getEyePosition().subtract(position());
                setPosRaw(getX(), getY() + toOwner.y * 0.045D, getZ());
                if (level().isClientSide) {
                    yOld = getY();
                }

                setDeltaMovement(getDeltaMovement().scale(0.95D).add(toOwner.normalize().scale(RETURN_ACCELERATION)));
                if (clientSideReturnTickCount == 0) {
                    playSound(ModSounds.TRYZUB_RETURN.get(), 10.0F, 1.0F);
                }
                clientSideReturnTickCount++;
            }
        }

        super.tick();
    }

    private static boolean isAcceptableReturnOwner(Entity owner) {
        return owner.isAlive() && (!(owner instanceof Player player) || !player.isSpectator());
    }

    public boolean isFoil() {
        return getWeaponItem().hasFoil();
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        Entity target = result.getEntity();
        Entity owner = getOwner();
        Entity attacker = owner != null ? owner : this;
        dealtDamage = true;

        if (target.hurt(ModDamageTypes.tryzub(level(), this, attacker), TRYZUB_DAMAGE)) {
            if (target.getType() == EntityType.ENDERMAN) {
                return;
            }

            if (target instanceof LivingEntity livingTarget) {
                applyKnockback(livingTarget);
                doPostHurtEffects(livingTarget);
            }
        }

        setDeltaMovement(getDeltaMovement().multiply(-0.01D, -0.1D, -0.01D));
        playSound(ModSounds.TRYZUB_HIT.get(), 1.0F, 1.0F);
    }

    public ItemStack getWeaponItem() {
        return getPickupItem();
    }

    @Override
    protected boolean tryPickup(Player player) {
        return super.tryPickup(player)
                || isNoPhysics() && ownedBy(player) && player.getInventory().add(getPickupItem());
    }

    @Override
    protected ItemStack getPickupItem() {
        return pickupItem.isEmpty() ? new ItemStack(ModItems.TRYZUB.get()) : pickupItem.copy();
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return ModSounds.TRYZUB_HIT_GROUND.get();
    }

    @Override
    public void playerTouch(Player player) {
        if (ownedBy(player) || getOwner() == null) {
            super.playerTouch(player);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        dealtDamage = tag.getBoolean("DealtDamage");
        if (tag.contains("TryzubItem", Tag.TAG_COMPOUND)) {
            pickupItem = ItemStack.of(tag.getCompound("TryzubItem"));
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("DealtDamage", dealtDamage);
        if (!pickupItem.isEmpty()) {
            tag.put("TryzubItem", pickupItem.save(new CompoundTag()));
        }
    }

    @Override
    public void tickDespawn() {
        if (pickup != Pickup.ALLOWED) {
            super.tickDespawn();
        }
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return true;
    }

    private void applyKnockback(LivingEntity target) {
        int strength = getKnockback();
        if (strength <= 0) return;
        Vec3 horizontal = getDeltaMovement().multiply(1.0D, 0.0D, 1.0D).normalize()
                .scale(strength * 0.6D);
        if (horizontal.lengthSqr() > 0.0D) {
            target.push(horizontal.x, 0.1D, horizontal.z);
        }
    }
}
