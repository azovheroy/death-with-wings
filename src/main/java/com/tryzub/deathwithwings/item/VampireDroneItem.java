package com.tryzub.deathwithwings.item;

import com.tryzub.deathwithwings.client.DroneItemRenderer;
import com.tryzub.deathwithwings.entity.ModEntities;
import com.tryzub.deathwithwings.entity.VampireDroneEntity;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

public class VampireDroneItem extends Item {
    public VampireDroneItem(Properties properties) {
        super(properties);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private DroneItemRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new DroneItemRenderer();
                }
                return renderer;
            }
        });
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos placePos = context.getClickedPos().relative(context.getClickedFace());
        Player player = context.getPlayer();

        if (!level.isClientSide) {
            VampireDroneEntity drone = ModEntities.VAMPIRE.get().create(level);
            if (drone == null) {
                return InteractionResult.FAIL;
            }

            double x = placePos.getX() + 0.5D;
            double y = placePos.getY() + VampireDroneEntity.COLLISION_BASE_OFFSET;
            double z = placePos.getZ() + 0.5D;
            float yaw = player == null ? 0.0F : player.getYRot();
            drone.moveTo(x, y, z, yaw, 0.0F);
            drone.setYRot(yaw);
            DroneItemState.loadInto(context.getItemInHand(), drone);
            level.addFreshEntity(drone);

            if (player == null || !player.getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
