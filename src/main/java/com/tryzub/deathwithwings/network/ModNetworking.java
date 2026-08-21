package com.tryzub.deathwithwings.network;

import com.tryzub.deathwithwings.DeathWithWingsMod;
import com.tryzub.deathwithwings.entity.VampireDroneEntity;
import com.tryzub.deathwithwings.entity.FpvDroneEntity;
import com.tryzub.deathwithwings.entity.TolokaEntity;
import com.tryzub.deathwithwings.economy.EconomySnapshot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetworking {
    private static final ResourceLocation CHANNEL_NAME = DeathWithWingsMod.id("main");
    private static PortChannel channel;

    private ModNetworking() {
    }

    public static void register() {
        String protocol = "15";
        channel = new PortChannel(NetworkRegistry.newSimpleChannel(
                CHANNEL_NAME,
                () -> protocol,
                protocol::equals,
                protocol::equals));

        channel.messageBuilder(ControlInputPacket.class)
                .encoder(ControlInputPacket::encode)
                .decoder(ControlInputPacket::decode)
                .consumerMainThread(ControlInputPacket::handle)
                .add();
        channel.messageBuilder(DropBombPacket.class)
                .encoder(DropBombPacket::encode)
                .decoder(DropBombPacket::decode)
                .consumerMainThread(DropBombPacket::handle)
                .add();
        channel.messageBuilder(RequestStopControlPacket.class)
                .encoder(RequestStopControlPacket::encode)
                .decoder(RequestStopControlPacket::decode)
                .consumerMainThread(RequestStopControlPacket::handle)
                .add();
        channel.messageBuilder(StartDroneControlPacket.class)
                .encoder(StartDroneControlPacket::encode)
                .decoder(StartDroneControlPacket::decode)
                .consumerMainThread(StartDroneControlPacket::handle)
                .add();
        channel.messageBuilder(StopDroneControlPacket.class)
                .encoder(StopDroneControlPacket::encode)
                .decoder(StopDroneControlPacket::decode)
                .consumerMainThread(StopDroneControlPacket::handle)
                .add();
        channel.messageBuilder(TolokaDetonationPacket.class)
                .encoder(TolokaDetonationPacket::encode)
                .decoder(TolokaDetonationPacket::decode)
                .consumerMainThread(TolokaDetonationPacket::handle)
                .add();
        channel.messageBuilder(TargetMarkerPacket.class)
                .encoder(TargetMarkerPacket::encode)
                .decoder(TargetMarkerPacket::decode)
                .consumerMainThread(TargetMarkerPacket::handle)
                .add();
        channel.messageBuilder(DroneDamageFeedbackPacket.class)
                .encoder(DroneDamageFeedbackPacket::encode)
                .decoder(DroneDamageFeedbackPacket::decode)
                .consumerMainThread(DroneDamageFeedbackPacket::handle)
                .add();
        channel.messageBuilder(PlayExplosionSoundPacket.class)
                .encoder(PlayExplosionSoundPacket::encode)
                .decoder(PlayExplosionSoundPacket::decode)
                .consumerMainThread(PlayExplosionSoundPacket::handle)
                .add();
        channel.messageBuilder(EconomySyncPacket.class)
                .encoder(EconomySyncPacket::encode)
                .decoder(EconomySyncPacket::decode)
                .consumerMainThread(EconomySyncPacket::handle)
                .add();
        channel.messageBuilder(RequestEconomyPacket.class)
                .encoder(RequestEconomyPacket::encode)
                .decoder(RequestEconomyPacket::decode)
                .consumerMainThread(RequestEconomyPacket::handle)
                .add();
        channel.messageBuilder(PurchaseEconomyPacket.class)
                .encoder(PurchaseEconomyPacket::encode)
                .decoder(PurchaseEconomyPacket::decode)
                .consumerMainThread(PurchaseEconomyPacket::handle)
                .add();
        channel.messageBuilder(StartFundraiserPacket.class)
                .encoder(StartFundraiserPacket::encode)
                .decoder(StartFundraiserPacket::decode)
                .consumerMainThread(StartFundraiserPacket::handle)
                .add();
        channel.messageBuilder(CancelFundraiserPacket.class)
                .encoder(CancelFundraiserPacket::encode)
                .decoder(CancelFundraiserPacket::decode)
                .consumerMainThread(CancelFundraiserPacket::handle)
                .add();
        channel.messageBuilder(Ak47ShootPacket.class)
                .encoder(Ak47ShootPacket::encode)
                .decoder(Ak47ShootPacket::decode)
                .consumerMainThread(Ak47ShootPacket::handle)
                .add();
        channel.messageBuilder(ReloadAk47Packet.class)
                .encoder(ReloadAk47Packet::encode)
                .decoder(ReloadAk47Packet::decode)
                .consumerMainThread(ReloadAk47Packet::handle)
                .add();
        channel.messageBuilder(ToggleAk47FireModePacket.class)
                .encoder(ToggleAk47FireModePacket::encode)
                .decoder(ToggleAk47FireModePacket::decode)
                .consumerMainThread(ToggleAk47FireModePacket::handle)
                .add();
        channel.messageBuilder(ToggleIntercomModePacket.class)
                .encoder(ToggleIntercomModePacket::encode)
                .decoder(ToggleIntercomModePacket::decode)
                .consumerMainThread(ToggleIntercomModePacket::handle)
                .add();
        channel.messageBuilder(Ak47MuzzleEffectPacket.class)
                .encoder(Ak47MuzzleEffectPacket::encode)
                .decoder(Ak47MuzzleEffectPacket::decode)
                .consumerMainThread(Ak47MuzzleEffectPacket::handle)
                .add();
        channel.messageBuilder(RequestArtilleryStrikePacket.class)
                .encoder(RequestArtilleryStrikePacket::encode)
                .decoder(RequestArtilleryStrikePacket::decode)
                .consumerMainThread(RequestArtilleryStrikePacket::handle)
                .add();
        channel.messageBuilder(ArtilleryStrikeStatePacket.class)
                .encoder(ArtilleryStrikeStatePacket::encode)
                .decoder(ArtilleryStrikeStatePacket::decode)
                .consumerMainThread(ArtilleryStrikeStatePacket::handle)
                .add();
        channel.messageBuilder(RequestMissileStrikePacket.class)
                .encoder(RequestMissileStrikePacket::encode)
                .decoder(RequestMissileStrikePacket::decode)
                .consumerMainThread(RequestMissileStrikePacket::handle)
                .add();
        channel.messageBuilder(MissileStrikeStatePacket.class)
                .encoder(MissileStrikeStatePacket::encode)
                .decoder(MissileStrikeStatePacket::decode)
                .consumerMainThread(MissileStrikeStatePacket::handle)
                .add();
        channel.messageBuilder(RequestRocketStrikePacket.class)
                .encoder(RequestRocketStrikePacket::encode)
                .decoder(RequestRocketStrikePacket::decode)
                .consumerMainThread(RequestRocketStrikePacket::handle)
                .add();
        channel.messageBuilder(RocketStrikeStatePacket.class)
                .encoder(RocketStrikeStatePacket::encode)
                .decoder(RocketStrikeStatePacket::decode)
                .consumerMainThread(RocketStrikeStatePacket::handle)
                .add();
        channel.messageBuilder(RequestMig29DeploymentPacket.class)
                .encoder(RequestMig29DeploymentPacket::encode)
                .decoder(RequestMig29DeploymentPacket::decode)
                .consumerMainThread(RequestMig29DeploymentPacket::handle)
                .add();
        channel.messageBuilder(RequestScannerEffectsPacket.class)
                .encoder(RequestScannerEffectsPacket::encode)
                .decoder(RequestScannerEffectsPacket::decode)
                .consumerMainThread(RequestScannerEffectsPacket::handle)
                .add();
        channel.messageBuilder(ScannerEffectsPacket.class)
                .encoder(ScannerEffectsPacket::encode)
                .decoder(ScannerEffectsPacket::decode)
                .consumerMainThread(ScannerEffectsPacket::handle)
                .add();
        channel.build();
    }

    public static void sendControlInput(ControlInputPacket packet) {
        channel.send(packet, PacketDistributor.SERVER.noArg());
    }

    public static void sendDropBomb(int droneId, boolean blank) {
        channel.send(new DropBombPacket(droneId, blank), PacketDistributor.SERVER.noArg());
    }

    public static void sendStopRequest(int droneId) {
        channel.send(new RequestStopControlPacket(droneId), PacketDistributor.SERVER.noArg());
    }

    public static void sendStartControl(ServerPlayer player, VampireDroneEntity drone) {
        channel.send(new StartDroneControlPacket(
                drone.getId(),
                drone.getCameraPitch(),
                player.getX(),
                player.getY(),
                player.getZ()), PacketDistributor.PLAYER.with(() -> player));
    }

    public static void sendStartControl(ServerPlayer player, FpvDroneEntity drone) {
        channel.send(new StartDroneControlPacket(
                drone.getId(),
                drone.getCameraPitch(),
                player.getX(),
                player.getY(),
                player.getZ()), PacketDistributor.PLAYER.with(() -> player));
    }

    public static void sendStartControl(ServerPlayer player, TolokaEntity drone) {
        channel.send(new StartDroneControlPacket(
                drone.getId(),
                drone.getCameraPitch(),
                player.getX(),
                player.getY(),
                player.getZ()), PacketDistributor.PLAYER.with(() -> player));
    }

    public static void sendTolokaDetonation(int droneId, boolean held) {
        channel.send(new TolokaDetonationPacket(droneId, held), PacketDistributor.SERVER.noArg());
    }

    public static void sendStopControl(ServerPlayer player, int droneId) {
        sendStopControl(player, droneId, false);
    }

    public static void sendStopControl(ServerPlayer player, int droneId, boolean destroyed) {
        channel.send(new StopDroneControlPacket(droneId, destroyed), PacketDistributor.PLAYER.with(() -> player));
    }

    public static void sendTargetMarker(ServerPlayer player, int droneId, String targetName) {
        channel.send(new TargetMarkerPacket(droneId, targetName), PacketDistributor.PLAYER.with(() -> player));
    }

    public static void sendDroneDamageFeedback(ServerPlayer player, int droneId, double x, double y, double z, float pitch) {
        channel.send(new DroneDamageFeedbackPacket(droneId, x, y, z, pitch), PacketDistributor.PLAYER.with(() -> player));
    }

    public static void sendExplosionSound(ServerPlayer player, double x, double y, double z, float power) {
        channel.send(new PlayExplosionSoundPacket(x, y, z, power), PacketDistributor.PLAYER.with(() -> player));
    }

    public static void sendEconomySnapshot(ServerPlayer player, EconomySnapshot snapshot) {
        channel.send(new EconomySyncPacket(snapshot), PacketDistributor.PLAYER.with(() -> player));
    }

    public static void requestEconomy() {
        channel.send(new RequestEconomyPacket(), PacketDistributor.SERVER.noArg());
    }

    public static void purchaseEconomy(int offerId, boolean usePoints) {
        channel.send(new PurchaseEconomyPacket(offerId, usePoints), PacketDistributor.SERVER.noArg());
    }

    public static void startFundraiser(long amount) {
        channel.send(new StartFundraiserPacket(amount), PacketDistributor.SERVER.noArg());
    }

    public static void cancelFundraiser() {
        channel.send(new CancelFundraiserPacket(), PacketDistributor.SERVER.noArg());
    }

    public static void shootAk47(boolean automatic) {
        channel.send(new Ak47ShootPacket(automatic), PacketDistributor.SERVER.noArg());
    }

    public static void reloadAk47() {
        channel.send(new ReloadAk47Packet(), PacketDistributor.SERVER.noArg());
    }

    public static void toggleAk47FireMode() {
        channel.send(new ToggleAk47FireModePacket(), PacketDistributor.SERVER.noArg());
    }

    public static void toggleIntercomMode() {
        channel.send(new ToggleIntercomModePacket(), PacketDistributor.SERVER.noArg());
    }

    public static void sendAk47MuzzleEffect(LivingEntity shooter, Vec3 muzzle, Vec3 direction, float pitch) {
        if (!(shooter.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        Ak47MuzzleEffectPacket packet = new Ak47MuzzleEffectPacket(
                muzzle.x,
                muzzle.y,
                muzzle.z,
                direction.x,
                direction.y,
                direction.z,
                pitch);
        double rangeSqr = 96.0D * 96.0D;
        for (ServerPlayer player : serverLevel.players()) {
            if (player.distanceToSqr(muzzle.x, muzzle.y, muzzle.z) <= rangeSqr) {
                channel.send(packet, PacketDistributor.PLAYER.with(() -> player));
            }
        }
    }

    public static void requestArtilleryStrike(
            double targetX,
            int targetY,
            double targetZ) {
        channel.send(
                new RequestArtilleryStrikePacket(
                        targetX,
                        targetY,
                        targetZ),
                PacketDistributor.SERVER.noArg());
    }

    public static void sendArtilleryState(
            ServerPlayer player,
            int remainingTicks,
            int firstImpactTicks) {
        channel.send(
                new ArtilleryStrikeStatePacket(
                        remainingTicks,
                        firstImpactTicks),
                PacketDistributor.PLAYER.with(() -> player));
    }

    public static void requestMissileStrike(
            double targetX,
            int targetY,
            double targetZ) {
        channel.send(
                new RequestMissileStrikePacket(
                        targetX,
                        targetY,
                        targetZ,
                        com.tryzub.deathwithwings.client.StrikeDropSettings.dropDestroyedBlocks()),
                PacketDistributor.SERVER.noArg());
    }

    public static void sendMissileState(
            ServerPlayer player,
            int remainingTicks) {
        channel.send(
                new MissileStrikeStatePacket(remainingTicks),
                PacketDistributor.PLAYER.with(() -> player));
    }

    public static void requestRocketStrike(
            double targetX,
            int targetY,
            double targetZ) {
        channel.send(
                new RequestRocketStrikePacket(targetX, targetY, targetZ,
                        com.tryzub.deathwithwings.client.StrikeDropSettings.dropDestroyedBlocks()),
                PacketDistributor.SERVER.noArg());
    }

    public static void requestMig29Deployment(double targetX, int targetY, double targetZ) {
        channel.send(new RequestMig29DeploymentPacket(targetX, targetY, targetZ),
                PacketDistributor.SERVER.noArg());
    }

    public static void requestScannerEffects(int entityId) {
        channel.send(new RequestScannerEffectsPacket(entityId), PacketDistributor.SERVER.noArg());
    }

    public static void sendScannerEffects(ServerPlayer player, ScannerEffectsPacket packet) {
        channel.send(packet, PacketDistributor.PLAYER.with(() -> player));
    }

    public static void sendRocketState(
            ServerPlayer player,
            int remainingTicks,
            int firstImpactTicks) {
        channel.send(
                new RocketStrikeStatePacket(remainingTicks, firstImpactTicks),
                PacketDistributor.PLAYER.with(() -> player));
    }

    /**
     * Keeps the 1.21 packet declaration layout while adapting the two argument
     * send order and discriminator allocation used by Forge 1.20.1.
     */
    private static final class PortChannel {
        private final SimpleChannel delegate;
        private int nextId;

        private PortChannel(SimpleChannel delegate) {
            this.delegate = delegate;
        }

        private <M> SimpleChannel.MessageBuilder<M> messageBuilder(Class<M> messageType) {
            return delegate.messageBuilder(messageType, nextId++);
        }

        private <M> void send(M message, PacketDistributor.PacketTarget target) {
            delegate.send(target, message);
        }

        private void build() {
            // Forge 1.20.1 registers each message when MessageBuilder#add is called.
        }
    }

}
