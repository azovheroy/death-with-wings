package com.tryzub.deathwithwings.economy;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class EconomySavedData extends SavedData {
    private static final String DATA_NAME = "deathwithwings_economy";
    private static final long FUNDRAISER_COOLDOWN_TICKS = EconomyRules.TICKS_PER_DAY * 3L;
    private static final Factory<EconomySavedData> FACTORY =
            new Factory<>(EconomySavedData::new, EconomySavedData::load, null);

    private final Map<UUID, Account> accounts = new HashMap<>();

    public static EconomySavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public static EconomySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        EconomySavedData data = new EconomySavedData();
        ListTag entries = tag.getList("Accounts", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompound(i);
            if (!entry.hasUUID("Player")) {
                continue;
            }
            Account account = new Account();
            account.pointTenths = Math.max(0, entry.contains("PointTenths")
                    ? entry.getInt("PointTenths")
                    : entry.getInt("Points") * 10);
            account.money = Math.max(0L, entry.getLong("Money"));
            account.lastIncomeDay = entry.getLong("LastIncomeDay");
            account.fundraiserAmount = Math.max(0L, entry.getLong("FundraiserAmount"));
            account.fundraiserStartTick = Math.max(0L, entry.getLong("FundraiserStart"));
            account.fundraiserEndTick = Math.max(0L, entry.getLong("FundraiserEnd"));
            account.fundraiserCooldownUntilTick = Math.max(0L, entry.getLong("FundraiserCooldownUntil"));
            account.reconnaissanceUnlocked = entry.getBoolean("ReconnaissanceUnlocked");
            data.accounts.put(entry.getUUID("Player"), account);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag entries = new ListTag();
        for (Map.Entry<UUID, Account> mapEntry : accounts.entrySet()) {
            Account account = mapEntry.getValue();
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", mapEntry.getKey());
            entry.putInt("PointTenths", account.pointTenths);
            entry.putInt("Points", account.pointTenths / 10);
            entry.putLong("Money", account.money);
            entry.putLong("LastIncomeDay", account.lastIncomeDay);
            entry.putLong("FundraiserAmount", account.fundraiserAmount);
            entry.putLong("FundraiserStart", account.fundraiserStartTick);
            entry.putLong("FundraiserEnd", account.fundraiserEndTick);
            entry.putLong("FundraiserCooldownUntil", account.fundraiserCooldownUntilTick);
            entry.putBoolean("ReconnaissanceUnlocked", account.reconnaissanceUnlocked);
            entries.add(entry);
        }
        tag.put("Accounts", entries);
        return tag;
    }

    public EconomySnapshot snapshot(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        Account account = getOrCreate(player.getUUID(), server);
        process(account, server);
        return snapshot(account, server);
    }

    public void addPoints(ServerPlayer player, int amount) {
        if (amount <= 0) {
            return;
        }
        Account account = getOrCreate(player.getUUID(), player.getServer());
        process(account, player.getServer());
        account.pointTenths = Math.min(Integer.MAX_VALUE, account.pointTenths + amount * 10);
        setDirty();
    }

    public void addMoney(ServerPlayer player, long amount) {
        if (amount <= 0L) {
            return;
        }
        Account account = getOrCreate(player.getUUID(), player.getServer());
        process(account, player.getServer());
        account.money = saturatingAdd(account.money, amount);
        setDirty();
    }

    public boolean spend(ServerPlayer player, int pointTenthsCost, long moneyCost, boolean usePoints) {
        Account account = getOrCreate(player.getUUID(), player.getServer());
        process(account, player.getServer());
        if (usePoints) {
            if (account.pointTenths < pointTenthsCost) {
                return false;
            }
            account.pointTenths -= pointTenthsCost;
        } else {
            if (account.money < moneyCost) {
                return false;
            }
            account.money -= moneyCost;
        }
        setDirty();
        return true;
    }

    public boolean unlockReconnaissance(ServerPlayer player, int pointTenthsCost) {
        Account account = getOrCreate(player.getUUID(), player.getServer());
        process(account, player.getServer());
        if (account.reconnaissanceUnlocked || account.pointTenths < pointTenthsCost) {
            return false;
        }
        account.pointTenths -= pointTenthsCost;
        account.reconnaissanceUnlocked = true;
        setDirty();
        return true;
    }

    public boolean isReconnaissanceUnlocked(ServerPlayer player) {
        Account account = getOrCreate(player.getUUID(), player.getServer());
        process(account, player.getServer());
        return account.reconnaissanceUnlocked;
    }

    public boolean startFundraiser(ServerPlayer player, long amount) {
        if (amount < EconomyRules.MIN_FUNDRAISER || amount > EconomyRules.MAX_FUNDRAISER) {
            return false;
        }
        MinecraftServer server = player.getServer();
        Account account = getOrCreate(player.getUUID(), server);
        process(account, server);
        if (account.fundraiserAmount > 0L) {
            return false;
        }
        long now = currentGameTick(server);
        if (now < account.fundraiserCooldownUntilTick) {
            return false;
        }

        account.fundraiserAmount = amount;
        account.fundraiserStartTick = now;
        account.fundraiserEndTick = now + EconomyRules.fundraiserDurationTicks(amount);
        setDirty();
        return true;
    }

    public boolean cancelFundraiser(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        Account account = getOrCreate(player.getUUID(), server);
        processIncome(account, server);
        if (account.fundraiserAmount <= 0L) {
            return false;
        }

        long now = currentGameTick(server);
        long total = Math.max(1L, account.fundraiserEndTick - account.fundraiserStartTick);
        long elapsed = Math.max(0L, Math.min(total, now - account.fundraiserStartTick));
        long earned = Math.max(0L, Math.min(account.fundraiserAmount,
                Math.floorDiv(account.fundraiserAmount * elapsed, total)));
        account.money = saturatingAdd(account.money, earned);
        clearFundraiser(account, now);
        setDirty();
        return true;
    }

    public boolean process(ServerPlayer player) {
        Account account = getOrCreate(player.getUUID(), player.getServer());
        return process(account, player.getServer()) >= 0L;
    }

    public long processAndGetCompletedFundraiser(ServerPlayer player) {
        Account account = getOrCreate(player.getUUID(), player.getServer());
        return process(account, player.getServer());
    }

    private Account getOrCreate(UUID playerId, MinecraftServer server) {
        Account existing = accounts.get(playerId);
        if (existing != null) {
            return existing;
        }
        Account account = new Account();
        account.lastIncomeDay = currentDay(server);
        accounts.put(playerId, account);
        setDirty();
        return account;
    }

    private long process(Account account, MinecraftServer server) {
        boolean changed = processIncome(account, server);
        long completedFundraiser = -1L;

        long now = currentGameTick(server);
        if (account.fundraiserAmount > 0L && now >= account.fundraiserEndTick) {
            completedFundraiser = account.fundraiserAmount;
            account.money = saturatingAdd(account.money, account.fundraiserAmount);
            clearFundraiser(account, account.fundraiserEndTick);
            changed = true;
        }
        if (changed) {
            setDirty();
        }
        return completedFundraiser;
    }

    private boolean processIncome(Account account, MinecraftServer server) {
        boolean changed = false;
        long day = currentDay(server);
        if (account.lastIncomeDay < 0L) {
            account.lastIncomeDay = day;
            changed = true;
        } else if (day > account.lastIncomeDay) {
            long elapsedDays = day - account.lastIncomeDay;
            account.money = saturatingAdd(account.money, saturatingMultiply(elapsedDays, EconomyRules.DAILY_INCOME));
            account.lastIncomeDay = day;
            changed = true;
        }
        return changed;
    }

    private void clearFundraiser(Account account, long now) {
        account.fundraiserAmount = 0L;
        account.fundraiserStartTick = 0L;
        account.fundraiserEndTick = 0L;
        account.fundraiserCooldownUntilTick = now + FUNDRAISER_COOLDOWN_TICKS;
    }

    private EconomySnapshot snapshot(Account account, MinecraftServer server) {
        long now = currentGameTick(server);
        long remaining = account.fundraiserAmount > 0L
                ? Math.max(0L, account.fundraiserEndTick - now)
                : 0L;
        long total = account.fundraiserAmount > 0L
                ? Math.max(0L, account.fundraiserEndTick - account.fundraiserStartTick)
                : 0L;
        long cooldown = account.fundraiserAmount <= 0L
                ? Math.max(0L, account.fundraiserCooldownUntilTick - now)
                : 0L;
        return new EconomySnapshot(account.pointTenths, account.money, account.fundraiserAmount, remaining, total,
                cooldown, account.reconnaissanceUnlocked);
    }

    private static long currentDay(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return Math.max(0L, Math.floorDiv(overworld.getDayTime(), EconomyRules.TICKS_PER_DAY));
    }

    private static long currentGameTick(MinecraftServer server) {
        return Math.max(0L, server.overworld().getGameTime());
    }

    private static long saturatingAdd(long left, long right) {
        if (right > 0L && left > Long.MAX_VALUE - right) {
            return Long.MAX_VALUE;
        }
        return left + right;
    }

    private static long saturatingMultiply(long left, long right) {
        if (left <= 0L || right <= 0L) {
            return 0L;
        }
        if (left > Long.MAX_VALUE / right) {
            return Long.MAX_VALUE;
        }
        return left * right;
    }

    private static final class Account {
        private int pointTenths;
        private long money;
        private long lastIncomeDay = -1L;
        private long fundraiserAmount;
        private long fundraiserStartTick;
        private long fundraiserEndTick;
        private long fundraiserCooldownUntilTick;
        private boolean reconnaissanceUnlocked;
    }
}
