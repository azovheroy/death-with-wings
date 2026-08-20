package cn.tryzub.mig29.item;

import cn.tryzub.mig29.client.Mig29ItemRenderer;
import cn.tryzub.mig29.entity.Mig29Entity;
import cn.tryzub.mig29.registry.ModEntities;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

public final class Mig29DeployerItem extends Item {
    public Mig29DeployerItem(Properties properties) { super(properties); }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new Mig29ItemRenderer();
                return renderer;
            }
        });
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        Mig29Entity plane = ModEntities.MIG29.get().create(level);
        if (plane == null) return InteractionResult.FAIL;
        var point = context.getClickLocation();
        plane.setPos(point.x, point.y + 0.05, point.z);
        plane.setInitialHeading(context.getPlayer() == null ? 0.0F : context.getPlayer().getYRot());
        level.addFreshEntity(plane);
        if (context.getPlayer() != null && !context.getPlayer().getAbilities().instabuild) context.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }
}
