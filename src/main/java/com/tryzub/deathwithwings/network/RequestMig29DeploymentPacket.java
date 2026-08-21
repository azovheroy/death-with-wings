package com.tryzub.deathwithwings.network;

import cn.tryzub.mig29.entity.Mig29Entity;
import cn.tryzub.mig29.registry.ModEntities;
import com.tryzub.deathwithwings.economy.EconomyService;
import com.tryzub.deathwithwings.strike.StrikeCoordinator;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server-authoritative purchase and deployment of a MiG-29 from the atlas. */
public record RequestMig29DeploymentPacket(double targetX, int targetY, double targetZ) {
    public static final int POINT_COST = 20;

    public static void encode(RequestMig29DeploymentPacket packet, FriendlyByteBuf buf) {
        buf.writeDouble(packet.targetX);
        buf.writeInt(packet.targetY);
        buf.writeDouble(packet.targetZ);
    }

    public static RequestMig29DeploymentPacket decode(FriendlyByteBuf buf) {
        return new RequestMig29DeploymentPacket(buf.readDouble(), buf.readInt(), buf.readDouble());
    }

    public static void handle(RequestMig29DeploymentPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        ServerPlayer player = context.getSender();
        if (player == null || !EconomyService.requireReconnaissanceAccess(player)) return;
        ServerLevel level = player.serverLevel();
        BlockPos target = BlockPos.containing(packet.targetX, packet.targetY, packet.targetZ);
        if (level.dimension() == Level.NETHER
                || isUnderground(player)
                || StrikeCoordinator.isActive(player.getUUID())
                || !level.hasChunkAt(target)) {
            player.displayClientMessage(Component.translatable("message.deathwithwings.mig29_deployment.unavailable"), true);
            return;
        }
        if (!EconomyService.spendStrikePoints(player, POINT_COST)) return;

        Mig29Entity plane = ModEntities.MIG29.get().create(level);
        if (plane == null) {
            EconomyService.addPoints(player, POINT_COST);
            player.displayClientMessage(Component.translatable("message.deathwithwings.mig29_deployment.failed"), true);
            return;
        }
        plane.setPos(packet.targetX, packet.targetY + 1.05D, packet.targetZ);
        plane.setInitialHeading(player.getYRot());
        if (!level.addFreshEntity(plane)) {
            EconomyService.addPoints(player, POINT_COST);
            player.displayClientMessage(Component.translatable("message.deathwithwings.mig29_deployment.failed"), true);
            return;
        }
        player.displayClientMessage(Component.translatable("message.deathwithwings.mig29_deployment.success"), true);
    }

    private static boolean isUnderground(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (level.dimension() == Level.END) return false;
        BlockPos pos = player.blockPosition();
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        return !level.canSeeSky(pos.above()) && player.getY() < surfaceY - 8.0D;
    }
}
