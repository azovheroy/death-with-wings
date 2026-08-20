package com.tryzub.deathwithwings.client;

import com.tryzub.deathwithwings.network.EconomySyncPacket;

public final class EconomyClientState {
    private static int pointTenths;
    private static long money;
    private static long fundraiserAmount;
    private static long fundraiserRemainingTicks;
    private static long fundraiserTotalTicks;
    private static long fundraiserCooldownTicks;
    private static boolean reconnaissanceUnlocked;
    private static long receivedAtNanos;

    private EconomyClientState() {
    }

    public static void update(EconomySyncPacket packet) {
        pointTenths = packet.pointTenths();
        money = packet.money();
        fundraiserAmount = packet.fundraiserAmount();
        fundraiserRemainingTicks = packet.fundraiserRemainingTicks();
        fundraiserTotalTicks = packet.fundraiserTotalTicks();
        fundraiserCooldownTicks = packet.fundraiserCooldownTicks();
        reconnaissanceUnlocked = packet.reconnaissanceUnlocked();
        receivedAtNanos = System.nanoTime();
    }

    public static int pointTenths() {
        return pointTenths;
    }

    public static long money() {
        return money;
    }

    public static long fundraiserAmount() {
        return fundraiserAmount;
    }

    public static long fundraiserRemainingTicks() {
        if (fundraiserAmount <= 0L) {
            return 0L;
        }
        long elapsedTicks = Math.max(0L, (System.nanoTime() - receivedAtNanos) / 50_000_000L);
        return Math.max(0L, fundraiserRemainingTicks - elapsedTicks);
    }

    public static long fundraiserTotalTicks() {
        return fundraiserTotalTicks;
    }

    public static long fundraiserCooldownTicks() {
        if (fundraiserCooldownTicks <= 0L) {
            return 0L;
        }
        long elapsedTicks = Math.max(0L, (System.nanoTime() - receivedAtNanos) / 50_000_000L);
        return Math.max(0L, fundraiserCooldownTicks - elapsedTicks);
    }

    public static boolean reconnaissanceUnlocked() {
        return reconnaissanceUnlocked;
    }

    public static void reset() {
        pointTenths = 0;
        money = 0L;
        fundraiserAmount = 0L;
        fundraiserRemainingTicks = 0L;
        fundraiserTotalTicks = 0L;
        fundraiserCooldownTicks = 0L;
        reconnaissanceUnlocked = false;
        receivedAtNanos = 0L;
    }
}
