package com.tryzub.deathwithwings.economy;

public final class EconomyRules {
    public static final long DAILY_INCOME = 10_000L;
    public static final long MIN_FUNDRAISER = 100_000L;
    public static final long MAX_FUNDRAISER = 1_000_000L;
    public static final long TICKS_PER_DAY = 24_000L;

    private EconomyRules() {
    }

    public static long fundraiserDurationTicks(long amount) {
        long clamped = Math.max(MIN_FUNDRAISER, Math.min(MAX_FUNDRAISER, amount));
        double progress = (clamped - MIN_FUNDRAISER)
                / (double) (MAX_FUNDRAISER - MIN_FUNDRAISER);
        double minutes = 10.0D * Math.pow(30.0D, progress);
        return Math.round(minutes * 60.0D * 20.0D);
    }
}
