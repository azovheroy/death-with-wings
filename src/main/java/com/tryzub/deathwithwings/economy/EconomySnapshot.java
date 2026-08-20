package com.tryzub.deathwithwings.economy;

public record EconomySnapshot(
        int pointTenths,
        long money,
        long fundraiserAmount,
        long fundraiserRemainingTicks,
        long fundraiserTotalTicks,
        long fundraiserCooldownTicks,
        boolean reconnaissanceUnlocked) {
}
