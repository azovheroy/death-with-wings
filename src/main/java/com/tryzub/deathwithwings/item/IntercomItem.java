package com.tryzub.deathwithwings.item;

import com.tryzub.deathwithwings.client.ConfigurableItemModelRenderer;
import com.tryzub.deathwithwings.entity.DeserterEntity;
import com.tryzub.deathwithwings.entity.InvaderEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

public class IntercomItem extends Item {
    private static final String MODE_TAG = "CommandMode";
    private static final String SELECTED_TAG = "SelectedDeserter";
    private static final String ASSEMBLY_SELECTED_TAG = "AssemblySelected";
    private static final double COMMAND_RANGE = 160.0D;
    private static final double ASSEMBLY_RADIUS = 512.0D;

    public IntercomItem(Properties properties) {
        super(properties);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new ConfigurableItemModelRenderer(ConfigurableItemModelRenderer.Style.INTERCOM);
                }
                return renderer;
            }
        });
    }

    public static CommandMode getMode(ItemStack stack) {
        if (!stack.is(ModItems.INTERCOM.get())) {
            return CommandMode.FOLLOW;
        }
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return CommandMode.byId(tag.getInt(MODE_TAG));
    }

    public static CommandMode cycleMode(ItemStack stack) {
        CommandMode mode = getMode(stack).next();
        setMode(stack, mode);
        return mode;
    }

    public static void setMode(ItemStack stack, CommandMode mode) {
        if (!stack.is(ModItems.INTERCOM.get())) {
            return;
        }
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putInt(MODE_TAG, mode.id);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static String getHudKey(ItemStack stack) {
        return switch (getMode(stack)) {
            case FOLLOW -> "screen.deathwithwings.intercom_hud.follow";
            case GUARD -> "screen.deathwithwings.intercom_hud.guard";
            case MARCH -> "screen.deathwithwings.intercom_hud.march";
            case ASSEMBLY_MARCH -> "screen.deathwithwings.intercom_hud.assembly_march";
        };
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof DeserterEntity deserter)) {
            return InteractionResult.PASS;
        }

        return interactWithDeserter(stack, player, deserter);
    }

    /**
     * Handles the command directly from the freedom fighter as well as from
     * the item's normal living-entity hook. Keeping this as one entry point
     * prevents Mob interaction ordering from turning a right-click into a
     * block-target command behind the fighter.
     */
    public static InteractionResult interactWithDeserter(ItemStack stack, Player player, DeserterEntity deserter) {
        if (!stack.is(ModItems.INTERCOM.get()) || !deserter.isAlive()) {
            return InteractionResult.PASS;
        }
        if (!player.level().isClientSide) {
            applyCommandToDeserter(player, stack, deserter);
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        if (player == null || !getMode(stack).usesBlockTarget()) {
            return InteractionResult.PASS;
        }

        return handleMarchTarget(player.level(), player, stack, context.getClickedPos())
                ? InteractionResult.sidedSuccess(player.level().isClientSide)
                : InteractionResult.FAIL;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        CommandMode mode = getMode(stack);
        if (mode != CommandMode.ASSEMBLY_MARCH) {
            DeserterEntity lookedAtDeserter = raycastCommandDeserter(level, player);
            if (lookedAtDeserter != null) {
                if (!level.isClientSide) {
                    applyCommandToDeserter(player, stack, lookedAtDeserter);
                }
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
        }

        if (!mode.usesBlockTarget()) {
            return InteractionResultHolder.pass(stack);
        }

        BlockPos target = raycastCommandBlock(level, player);
        if (target == null) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.deathwithwings.intercom_invalid_target"), true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        handleMarchTarget(level, player, stack, target);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static void applyCommandToDeserter(Player player, ItemStack stack, DeserterEntity deserter) {
        deserter.setDeserterCommandOwner(player);
        switch (getMode(stack)) {
            case FOLLOW -> {
                deserter.setDeserterCommand(InvaderEntity.DeserterCommand.FOLLOW);
                player.displayClientMessage(Component.translatable("message.deathwithwings.intercom_follow"), true);
            }
            case GUARD -> {
                deserter.setDeserterCommand(InvaderEntity.DeserterCommand.GUARD);
                player.displayClientMessage(Component.translatable("message.deathwithwings.intercom_guard"), true);
            }
            case MARCH -> {
                clearAssemblySelection(stack);
                setSelectedDeserter(stack, deserter.getUUID());
                player.displayClientMessage(Component.translatable("message.deathwithwings.intercom_selected"), true);
            }
            case ASSEMBLY_MARCH -> {
                clearSelectedDeserter(stack);
                setAssemblySelected(stack, true);
                player.displayClientMessage(Component.translatable("message.deathwithwings.intercom_assembly_selected"), true);
            }
        }
    }

    private static boolean handleMarchTarget(Level level, Player player, ItemStack stack, BlockPos target) {
        if (level.isClientSide) {
            return true;
        }

        if (!(level instanceof ServerLevel serverLevel)) {
            player.displayClientMessage(Component.translatable("message.deathwithwings.intercom_no_selection"), true);
            return true;
        }

        if (!isValidCommandBlock(level, target)) {
            player.displayClientMessage(Component.translatable("message.deathwithwings.intercom_invalid_target"), true);
            return true;
        }

        if (getMode(stack) == CommandMode.ASSEMBLY_MARCH) {
            clearSelectedDeserter(stack);
            setAssemblySelected(stack, true);
            int count = commandAllDeserters(serverLevel, player, target.above());
            if (count <= 0) {
                player.displayClientMessage(Component.translatable("message.deathwithwings.intercom_no_fighters"), true);
                return true;
            }
            player.displayClientMessage(Component.translatable("message.deathwithwings.intercom_assembly_march"), true);
            return true;
        }

        UUID selected = getSelectedDeserter(stack);
        if (selected == null
                || !(serverLevel.getEntity(selected) instanceof DeserterEntity deserter)
                || !deserter.isAlive()) {
            player.displayClientMessage(Component.translatable("message.deathwithwings.intercom_no_selection"), true);
            return true;
        }
        deserter.setDeserterMarchTarget(target.above());
        player.displayClientMessage(Component.translatable("message.deathwithwings.intercom_march"), true);
        return true;
    }

    private static int commandAllDeserters(ServerLevel level, Player player, BlockPos target) {
        AABB area = player.getBoundingBox().inflate(ASSEMBLY_RADIUS);
        int count = 0;
        for (DeserterEntity deserter : level.getEntitiesOfClass(DeserterEntity.class, area,
                LivingEntity::isAlive)) {
            deserter.setDeserterMarchTarget(target);
            count++;
        }
        return count;
    }

    private static BlockPos raycastCommandBlock(Level level, Player player) {
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(COMMAND_RANGE));
        HitResult hit = level.clip(new ClipContext(
                start,
                end,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                player));
        if (hit.getType() != HitResult.Type.BLOCK || !(hit instanceof BlockHitResult blockHit)) {
            return null;
        }
        return blockHit.getBlockPos();
    }

    private static DeserterEntity raycastCommandDeserter(Level level, Player player) {
        Vec3 start = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = start.add(look.scale(COMMAND_RANGE));
        double blockLimit = COMMAND_RANGE * COMMAND_RANGE;
        HitResult blockHit = level.clip(new ClipContext(
                start,
                end,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                player));
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            blockLimit = start.distanceToSqr(blockHit.getLocation());
        }

        AABB searchBox = player.getBoundingBox().expandTowards(look.scale(COMMAND_RANGE)).inflate(1.0D);
        DeserterEntity best = null;
        double bestDistance = blockLimit;
        for (Entity entity : level.getEntities(player, searchBox, entity -> entity instanceof DeserterEntity && entity.isAlive())) {
            AABB pickBox = entity.getBoundingBox().inflate(entity.getPickRadius() + 0.35D);
            Optional<Vec3> hit = pickBox.clip(start, end);
            if (hit.isEmpty()) {
                continue;
            }
            double distance = start.distanceToSqr(hit.get());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = (DeserterEntity) entity;
            }
        }
        return best;
    }

    private static boolean isValidCommandBlock(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.isAir()
                && state.getFluidState().isEmpty()
                && Block.isShapeFullBlock(state.getCollisionShape(level, pos));
    }

    private static void setSelectedDeserter(ItemStack stack, UUID uuid) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putUUID(SELECTED_TAG, uuid);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    private static void clearSelectedDeserter(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.remove(SELECTED_TAG);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    private static UUID getSelectedDeserter(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.hasUUID(SELECTED_TAG) ? tag.getUUID(SELECTED_TAG) : null;
    }

    private static void setAssemblySelected(ItemStack stack, boolean selected) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putBoolean(ASSEMBLY_SELECTED_TAG, selected);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    private static void clearAssemblySelection(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.remove(ASSEMBLY_SELECTED_TAG);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    private static boolean isAssemblySelected(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.getBoolean(ASSEMBLY_SELECTED_TAG);
    }

    public enum CommandMode {
        FOLLOW(0),
        GUARD(1),
        MARCH(2),
        ASSEMBLY_MARCH(3);

        private final int id;

        CommandMode(int id) {
            this.id = id;
        }

        private CommandMode next() {
            return byId(Mth.positiveModulo(id + 1, values().length));
        }

        private boolean usesBlockTarget() {
            return this == MARCH || this == ASSEMBLY_MARCH;
        }

        private static CommandMode byId(int id) {
            for (CommandMode mode : values()) {
                if (mode.id == id) {
                    return mode;
                }
            }
            return FOLLOW;
        }
    }
}
