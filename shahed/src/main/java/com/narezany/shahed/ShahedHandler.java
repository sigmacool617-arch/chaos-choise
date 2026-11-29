package com.narezany.shahed;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingDeathEvent;

/**
 * Слушает смерти мобов: если добил меч с «Шахедом» — запускает дрон
 * к телу убитого.
 */
public class ShahedHandler {

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.entityLiving == null || event.source == null) {
            return;
        }
        // взрыв дрона не должен запускать новые дроны
        if ("shahed".equals(event.source.damageType)) {
            return;
        }
        Entity killer = event.source.getEntity();
        if (!(killer instanceof EntityPlayer)) {
            return;
        }
        EntityPlayer player = (EntityPlayer) killer;
        ItemStack held = player.getHeldItem();
        if (held == null) {
            return;
        }
        int level = EnchantmentHelper.getEnchantmentLevel(Shahed.enchantment.effectId, held);
        if (level <= 0) {
            return;
        }
        if (level > 5) {
            level = 5;
        }
        World world = event.entityLiving.worldObj;
        if (world == null || world.isRemote) {
            return;
        }
        EntityShahed drone = new EntityShahed(world, player,
                event.entityLiving.posX,
                event.entityLiving.posY + event.entityLiving.height / 2.0F,
                event.entityLiving.posZ,
                level);
        world.spawnEntityInWorld(drone);
    }
}
