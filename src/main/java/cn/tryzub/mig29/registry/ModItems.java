package cn.tryzub.mig29.registry;

import cn.tryzub.mig29.Mig29Mod;
import cn.tryzub.mig29.item.Mig29DeployerItem;
import cn.tryzub.mig29.item.MissileItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> REGISTER = DeferredRegister.create(ForgeRegistries.ITEMS, Mig29Mod.MOD_ID);
    public static final RegistryObject<Item> MIG29_DEPLOYER = REGISTER.register("mig29_deployer",
            () -> new Mig29DeployerItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> MISSILE = REGISTER.register("missile",
            () -> new MissileItem(new Item.Properties().stacksTo(64)));
    private ModItems() {}
}
