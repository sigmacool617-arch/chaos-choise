package com.narezany.shahed;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.registry.EntityRegistry;
import net.minecraft.enchantment.Enchantment;
import net.minecraftforge.common.MinecraftForge;

/**
 * Шахед: зачарование только на меч. Когда меч убивает моба, к его телу
 * летит беспилотник (сквозь стены) и взрывается на 3x3x3, нанося урон
 * живым существам. Блоки при этом не разрушаются.
 */
@Mod(modid = Shahed.MODID,
        name = "Shahed",
        version = Shahed.VERSION,
        acceptableRemoteVersions = "*",
        acceptedMinecraftVersions = "[1.7.10]")
public class Shahed {

    public static final String MODID = "shahed";
    public static final String VERSION = "1.0.0";

    /** Урон взрыва по уровням зачарования (0 — заглушка). */
    public static final float[] DAMAGE = {0.0F, 3.0F, 5.0F, 7.0F, 10.0F, 15.0F};

    @Mod.Instance(MODID)
    public static Shahed instance;

    @SidedProxy(clientSide = "com.narezany.shahed.ClientProxy",
            serverSide = "com.narezany.shahed.CommonProxy")
    public static CommonProxy proxy;

    public static EnchantmentShahed enchantment;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        enchantment = new EnchantmentShahed(100);
        // чтобы зачарование можно было получить книгой и применить на наковальне
        Enchantment.addToBookList(enchantment);

        EntityRegistry.registerModEntity(EntityShahed.class, "shahed", 0, this, 64, 1, true);
        MinecraftForge.EVENT_BUS.register(new ShahedHandler());
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        proxy.registerRenderers();
    }
}
