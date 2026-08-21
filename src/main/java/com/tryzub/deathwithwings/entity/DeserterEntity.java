package com.tryzub.deathwithwings.entity;

import com.tryzub.deathwithwings.sound.ModSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.tags.DamageTypeTags;
import com.tryzub.deathwithwings.item.IntercomItem;
import com.tryzub.deathwithwings.item.ModItems;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;

import java.util.List;

public final class DeserterEntity extends InvaderEntity {
    private static final int MAX_FOOD_LEVEL = 20;
    private static final int KILLS_PER_LEVEL = 10;
    private static final int MAX_COMBAT_LEVEL = 3;
    private static final int EFFECT_REFRESH_TICKS = 100;
    private static final float GUARANTEED_ARMOR_DROP_CHANCE = 2.0F;
    private static final List<EquipmentSlot> ARMOR_SLOTS = List.of(
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final EntityDataAccessor<Integer> FOOD_LEVEL =
            SynchedEntityData.defineId(DeserterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SATURATION_LEVEL =
            SynchedEntityData.defineId(DeserterEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> EXHAUSTION_LEVEL =
            SynchedEntityData.defineId(DeserterEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> COMBAT_LEVEL =
            SynchedEntityData.defineId(DeserterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LEVEL_KILLS =
            SynchedEntityData.defineId(DeserterEntity.class, EntityDataSerializers.INT);

    private int foodTickTimer;

    public DeserterEntity(EntityType<? extends DeserterEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public boolean isDeserter() {
        return true;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FOOD_LEVEL, MAX_FOOD_LEVEL);
        entityData.define(SATURATION_LEVEL, 5.0F);
        entityData.define(EXHAUSTION_LEVEL, 0.0F);
        entityData.define(COMBAT_LEVEL, 0);
        entityData.define(LEVEL_KILLS, 0);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide) {
            tickFoodHealing();
            if (tickCount % EFFECT_REFRESH_TICKS == 0) {
                applyCombatLevelEffects();
            }
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(ModItems.INTERCOM.get())) {
            return IntercomItem.interactWithDeserter(stack, player, this);
        }
        if (stack.getItem() instanceof ArmorItem armorItem) {
            EquipmentSlot slot = armorItem.getEquipmentSlot();
            if (isSupportedArmorSlot(slot)) {
                if (!level().isClientSide) {
                    equipPlayerArmor(player, stack, slot);
                }
                return InteractionResult.sidedSuccess(level().isClientSide);
            }
        }
        if (stack.isEmpty() && hasEquippedArmor()) {
            if (!level().isClientSide) {
                returnArmorToPlayer(player);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        FoodProperties food = stack.getItem().getFoodProperties();
        if (food != null) {
            if (getFoodLevel() >= MAX_FOOD_LEVEL) {
                return InteractionResult.sidedSuccess(level().isClientSide);
            }

            if (!level().isClientSide) {
                eat(food);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }

        return super.mobInteract(player, hand);
    }

    private void equipPlayerArmor(Player player, ItemStack heldStack, EquipmentSlot slot) {
        ItemStack replacement = heldStack.copyWithCount(1);
        ItemStack previous = getItemBySlot(slot).copy();

        setItemSlot(slot, replacement);
        setDropChance(slot, GUARANTEED_ARMOR_DROP_CHANCE);
        if (!player.getAbilities().instabuild) {
            heldStack.shrink(1);
        }

        if (!previous.isEmpty() && !player.getInventory().add(previous)) {
            player.drop(previous, false);
        }
    }

    private boolean hasEquippedArmor() {
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (!getItemBySlot(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private void returnArmorToPlayer(Player player) {
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack equipped = getItemBySlot(slot);
            if (equipped.isEmpty()) {
                continue;
            }
            ItemStack returned = equipped.copy();
            setItemSlot(slot, ItemStack.EMPTY);
            if (!player.getInventory().add(returned)) {
                player.drop(returned, false);
            }
        }
    }

    private static boolean isSupportedArmorSlot(EquipmentSlot slot) {
        return slot == EquipmentSlot.HEAD
                || slot == EquipmentSlot.CHEST
                || slot == EquipmentSlot.LEGS
                || slot == EquipmentSlot.FEET;
    }

    @Override
    protected void hurtArmor(DamageSource source, float amount) {
        hurtEquipment(source, amount,
                EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD);
    }

    @Override
    protected void hurtHelmet(DamageSource source, float amount) {
        hurtEquipment(source, amount, EquipmentSlot.HEAD);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setFoodLevel(tag.contains("FoodLevel") ? tag.getInt("FoodLevel") : MAX_FOOD_LEVEL);
        setSaturationLevel(tag.contains("SaturationLevel") ? tag.getFloat("SaturationLevel") : 5.0F);
        setExhaustionLevel(tag.getFloat("ExhaustionLevel"));
        setCombatLevel(tag.getInt("CombatLevel"));
        setLevelKills(tag.getInt("LevelKills"));
        foodTickTimer = tag.getInt("FoodTickTimer");
        refreshArmorDropChances();
        applyCombatLevelEffects();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("FoodLevel", getFoodLevel());
        tag.putFloat("SaturationLevel", getSaturationLevel());
        tag.putFloat("ExhaustionLevel", getExhaustionLevel());
        tag.putInt("CombatLevel", getCombatLevel());
        tag.putInt("LevelKills", getLevelKills());
        tag.putInt("FoodTickTimer", foodTickTimer);
    }

    private void refreshArmorDropChances() {
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (!getItemBySlot(slot).isEmpty()) {
                setDropChance(slot, GUARANTEED_ARMOR_DROP_CHANCE);
            }
        }
    }

    public int getCombatLevel() {
        return entityData.get(COMBAT_LEVEL);
    }

    public float getAkDamageMultiplier() {
        return switch (getCombatLevel()) {
            case 1 -> 1.25F;
            case 2 -> 1.5F;
            case 3 -> 2.0F;
            default -> 1.0F;
        };
    }

    public void recordHostileKill(Entity killed) {
        if (level().isClientSide || getCombatLevel() >= MAX_COMBAT_LEVEL || !countsForRank(killed)) {
            return;
        }

        int kills = getLevelKills() + 1;
        while (kills >= KILLS_PER_LEVEL && getCombatLevel() < MAX_COMBAT_LEVEL) {
            kills -= KILLS_PER_LEVEL;
            setCombatLevel(getCombatLevel() + 1);
            applyCombatLevelEffects();
            playPromotionSound();
        }
        setLevelKills(getCombatLevel() >= MAX_COMBAT_LEVEL ? 0 : kills);
    }

    private void eat(FoodProperties food) {
        setFoodLevel(Math.min(food.getNutrition() + getFoodLevel(), MAX_FOOD_LEVEL));
        setSaturationLevel(Math.min(getSaturationLevel()
                + food.getNutrition() * food.getSaturationModifier() * 2.0F, getFoodLevel()));
    }

    private void hurtEquipment(DamageSource source, float amount, EquipmentSlot... slots) {
        if (amount <= 0.0F) return;
        int durabilityDamage = Math.max(1, (int) (amount / 4.0F));
        for (EquipmentSlot slot : slots) {
            ItemStack stack = getItemBySlot(slot);
            if ((!source.is(DamageTypeTags.IS_FIRE) || !stack.getItem().isFireResistant())
                    && stack.getItem() instanceof ArmorItem) {
                stack.hurtAndBreak(durabilityDamage, this, wearer -> wearer.broadcastBreakEvent(slot));
            }
        }
    }

    private void tickFoodHealing() {
        if (!level().getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION) || getHealth() >= getMaxHealth()) {
            foodTickTimer = 0;
            return;
        }

        if (getFoodLevel() >= MAX_FOOD_LEVEL && getSaturationLevel() > 0.0F) {
            foodTickTimer++;
            if (foodTickTimer >= 10) {
                heal(1.0F);
                addExhaustion(6.0F);
                foodTickTimer = 0;
            }
        } else if (getFoodLevel() >= 18) {
            foodTickTimer++;
            if (foodTickTimer >= 80) {
                heal(1.0F);
                addExhaustion(6.0F);
                foodTickTimer = 0;
            }
        } else {
            foodTickTimer = 0;
        }
    }

    private void addExhaustion(float amount) {
        setExhaustionLevel(getExhaustionLevel() + amount);
        while (getExhaustionLevel() > 4.0F) {
            setExhaustionLevel(getExhaustionLevel() - 4.0F);
            if (getSaturationLevel() > 0.0F) {
                setSaturationLevel(Math.max(getSaturationLevel() - 1.0F, 0.0F));
            } else if (getFoodLevel() > 0) {
                setFoodLevel(getFoodLevel() - 1);
            }
        }
    }

    private void applyCombatLevelEffects() {
        int level = getCombatLevel();
        if (level <= 0) {
            return;
        }

        addPermanentEffect(MobEffects.MOVEMENT_SPEED, level == 3 ? 1 : 0);
        addPermanentEffect(MobEffects.HEALTH_BOOST, level - 1);
        addPermanentEffect(MobEffects.DAMAGE_RESISTANCE, level - 1);
        if (level >= 2) {
            addPermanentEffect(MobEffects.REGENERATION, level == 3 ? 1 : 0);
        }
        if (level >= 3) {
            addPermanentEffect(MobEffects.FIRE_RESISTANCE, 0);
            addPermanentEffect(MobEffects.WATER_BREATHING, 0);
            addPermanentEffect(MobEffects.SLOW_FALLING, 0);
        }
    }

    private void addPermanentEffect(MobEffect effect, int amplifier) {
        addEffect(new MobEffectInstance(effect, EFFECT_REFRESH_TICKS + 40, amplifier, true, false, false));
    }

    private void playPromotionSound() {
        float levelPitch = 1.0F + getCombatLevel() * 0.04F;
        level().playSound(null, getX(), getY(), getZ(),
                ModSounds.DESERTER_PROMOTE.get(), SoundSource.NEUTRAL, 1.0F, levelPitch);
    }

    private boolean countsForRank(Entity killed) {
        if (!(killed instanceof LivingEntity)) {
            return false;
        }
        if (killed instanceof InvaderEntity invader) {
            return !invader.isDeserter();
        }
        return killed instanceof Enemy;
    }

    private int getFoodLevel() {
        return entityData.get(FOOD_LEVEL);
    }

    private void setFoodLevel(int foodLevel) {
        entityData.set(FOOD_LEVEL, Mth.clamp(foodLevel, 0, MAX_FOOD_LEVEL));
        if (getSaturationLevel() > foodLevel) {
            setSaturationLevel(foodLevel);
        }
    }

    private float getSaturationLevel() {
        return entityData.get(SATURATION_LEVEL);
    }

    private void setSaturationLevel(float saturationLevel) {
        entityData.set(SATURATION_LEVEL, Mth.clamp(saturationLevel, 0.0F, getFoodLevel()));
    }

    private float getExhaustionLevel() {
        return entityData.get(EXHAUSTION_LEVEL);
    }

    private void setExhaustionLevel(float exhaustionLevel) {
        entityData.set(EXHAUSTION_LEVEL, Math.max(0.0F, exhaustionLevel));
    }

    private void setCombatLevel(int combatLevel) {
        entityData.set(COMBAT_LEVEL, Mth.clamp(combatLevel, 0, MAX_COMBAT_LEVEL));
    }

    private int getLevelKills() {
        return entityData.get(LEVEL_KILLS);
    }

    private void setLevelKills(int levelKills) {
        entityData.set(LEVEL_KILLS, Math.max(0, levelKills));
    }
}
