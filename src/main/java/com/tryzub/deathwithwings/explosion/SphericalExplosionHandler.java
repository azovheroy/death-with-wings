package com.tryzub.deathwithwings.explosion;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

import java.util.List;

/** Spherical, resistance-aware block selection for destructive explosions. */
@net.neoforged.fml.common.EventBusSubscriber(modid = DeathWithWingsMod.MODID)
public final class SphericalExplosionHandler {
    private SphericalExplosionHandler() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        Explosion explosion = event.getExplosion();
        Explosion.BlockInteraction interaction = explosion.getBlockInteraction();
        if (interaction != Explosion.BlockInteraction.DESTROY
                && interaction != Explosion.BlockInteraction.DESTROY_WITH_DECAY) return;
        float power = explosion.radius();
        if (!(power > 0.0F) || !Float.isFinite(power)) return;

        Level level = event.getLevel();
        Vec3 center = explosion.center();
        double radius = power * 1.3D * 0.3D / 0.225D;
        double radiusSq = radius * radius;
        float rayPower = power * 1.3F;
        ExplosionDamageCalculator calculator = new ExplosionDamageCalculator();
        List<BlockPos> blocks = event.getAffectedBlocks();
        blocks.clear();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int minY = Math.max(level.getMinBuildHeight(), Mth.floor(center.y - radius));
        int maxY = Math.min(level.getMaxBuildHeight() - 1, Mth.floor(center.y + radius));
        for (int x = Mth.floor(center.x - radius); x <= Mth.floor(center.x + radius); x++) {
            double dx = x + 0.5D - center.x;
            for (int y = minY; y <= maxY; y++) {
                double dy = y + 0.5D - center.y;
                double xy = dx * dx + dy * dy;
                if (xy > radiusSq) continue;
                for (int z = Mth.floor(center.z - radius); z <= Mth.floor(center.z + radius); z++) {
                    double dz = z + 0.5D - center.z;
                    if (xy + dz * dz > radiusSq) continue;
                    cursor.set(x, y, z);
                    BlockState state = level.getBlockState(cursor);
                    FluidState fluid = state.getFluidState();
                    if (state.isAir() && fluid.isEmpty()) continue;
                    float remaining = rayPower;
                    var resistance = calculator.getBlockExplosionResistance(explosion, level, cursor, state, fluid);
                    if (resistance.isPresent()) remaining -= (resistance.get() + 0.3F) * 0.3F;
                    if (remaining > 0.0F && calculator.shouldBlockExplode(explosion, level, cursor, state, remaining)) {
                        blocks.add(cursor.immutable());
                    }
                }
            }
        }
    }
}
