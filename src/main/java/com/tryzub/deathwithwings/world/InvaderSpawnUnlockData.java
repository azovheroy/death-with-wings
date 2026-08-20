package com.tryzub.deathwithwings.world;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Persistent, world-wide progression gate for natural invader spawning. */
public final class InvaderSpawnUnlockData extends SavedData {
    private static final String DATA_NAME = "deathwithwings_invader_spawn_unlock";
    private static final Factory<InvaderSpawnUnlockData> FACTORY =
            new Factory<>(InvaderSpawnUnlockData::new, InvaderSpawnUnlockData::load, null);

    private boolean unlocked;

    public static InvaderSpawnUnlockData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public static InvaderSpawnUnlockData load(CompoundTag tag, HolderLookup.Provider registries) {
        InvaderSpawnUnlockData data = new InvaderSpawnUnlockData();
        data.unlocked = tag.getBoolean("Unlocked");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("Unlocked", unlocked);
        return tag;
    }

    public boolean isUnlocked() {
        return unlocked;
    }

    public void unlock() {
        if (!unlocked) {
            unlocked = true;
            setDirty();
        }
    }
}
