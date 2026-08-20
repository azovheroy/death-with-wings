package com.tryzub.deathwithwings.item;

import com.tryzub.deathwithwings.client.TolokaItemRenderer;
import com.tryzub.deathwithwings.entity.ModEntities;
import com.tryzub.deathwithwings.entity.TolokaEntity;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

public class TolokaItem extends Item {
    private final boolean lavaVariant;

    public TolokaItem(Properties properties) {
        this(properties, false);
    }

    public TolokaItem(Properties properties, boolean lavaVariant) {
        super(properties);
        this.lavaVariant = lavaVariant;
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private TolokaItemRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new TolokaItemRenderer(lavaVariant);
                }
                return renderer;
            }
        });
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResultHolder.fail(stack);
        }

        BlockPos waterPos = hit.getBlockPos();
        boolean stillWater = level.getFluidState(waterPos).is(FluidTags.WATER)
                && level.getFluidState(waterPos).isSource();
        boolean stillLava = lavaVariant
                && level.getFluidState(waterPos).is(FluidTags.LAVA)
                && level.getFluidState(waterPos).isSource();
        if (!stillWater && !stillLava) {
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide && player instanceof ServerPlayer) {
            TolokaEntity drone = lavaVariant
                    ? ModEntities.LAVA_TOLOKA.get().create(level)
                    : ModEntities.TOLOKA.get().create(level);
            if (drone == null) {
                return InteractionResultHolder.fail(stack);
            }
            double x = waterPos.getX() + 0.5D;
            boolean coveredBySupportedFluid = level.getFluidState(waterPos.above()).is(FluidTags.WATER)
                    || (lavaVariant && level.getFluidState(waterPos.above()).is(FluidTags.LAVA));
            double targetBodyCenterY = coveredBySupportedFluid
                    ? waterPos.getY() + 0.5D
                    : waterPos.getY() + 1.0D - TolokaEntity.SURFACE_SUBMERGENCE;
            double y = targetBodyCenterY - TolokaEntity.BODY_CENTER_FROM_BASE;
            double z = waterPos.getZ() + 0.5D;
            float yaw = player.getYRot();
            drone.moveTo(x, y, z, yaw, 0.0F);
            drone.setYRot(yaw);
            TolokaItemState.loadInto(stack, drone);
            if (!level.noCollision(drone)) {
                return InteractionResultHolder.fail(stack);
            }
            level.addFreshEntity(drone);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
