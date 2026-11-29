package com.narezany.shahed;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;

/**
 * Зачарование «Шахед». Только на меч, 5 уровней.
 * Урон взрыва задаётся в {@link Shahed#DAMAGE}.
 */
public class EnchantmentShahed extends Enchantment {

    public EnchantmentShahed(int id) {
        super(id, 5, EnumEnchantmentType.weapon);
        setName("shahed");
    }

    /** 5 уровней. */
    @Override
    public int getMaxLevel() {
        return 5;
    }

    @Override
    public int getMinEnchantability(int level) {
        // уровень V (25) достижим на столе с 15 книжными полками (сила 30)
        return 1 + (level - 1) * 6;
    }

    @Override
    public int getMaxEnchantability(int level) {
        return getMinEnchantability(level) + 25;
    }

    /** Зачарование ложится только на мечи. */
    @Override
    public boolean canApply(ItemStack stack) {
        return stack != null && stack.getItem() instanceof ItemSword;
    }

    /** То же самое для стола зачарования. */
    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack) {
        return canApply(stack);
    }
}
