package com.tryzub.deathwithwings.item;

import com.tryzub.deathwithwings.client.FpvItemRenderer;
import com.tryzub.deathwithwings.entity.FpvDroneEntity;
import com.tryzub.deathwithwings.entity.ModEntities;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

public class FpvDroneItem extends Item {
    private static final Component NO_LAUNCH_SPACE =
            Component.translatable("message.deathwithwings.fpv_no_launch_space");

    public FpvDroneItem(Properties properties) {
        super(properties);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private FpvItemRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new FpvItemRenderer();
                }
                return renderer;
            }
        });
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean hasRemoteHeadgear = RemoteControlHeadgear.isWearing(player);
        if (hand != InteractionHand.MAIN_HAND || !hasRemoteHeadgear) {
            return InteractionResultHolder.pass(stack);
        }

        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            Vec3 look = player.getLookAngle();
            Vec3 eye = player.getEyePosition();
            Vec3 spawn = eye.add(look.scale(1.35D));
            HitResult obstruction = level.clip(new ClipContext(
                    eye,
                    spawn,
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    player));
            if (obstruction.getType() != HitResult.Type.MISS) {
                player.displayClientMessage(NO_LAUNCH_SPACE, true);
                return InteractionResultHolder.fail(stack);
            }

            FpvDroneEntity fpv = ModEntities.FPV.get().create(level);
            if (fpv == null) {
                return InteractionResultHolder.fail(stack);
            }
            fpv.moveTo(spawn.x, spawn.y - FpvDroneEntity.COLLISION_HEIGHT * 0.5D, spawn.z,
                    player.getYRot(), player.getXRot());
            fpv.setYRot(player.getYRot());
            fpv.setCameraPitch(player.getXRot());
            fpv.setDeltaMovement(look.scale(0.18D));
            level.addFreshEntity(fpv);
            fpv.beginControl(serverPlayer);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
