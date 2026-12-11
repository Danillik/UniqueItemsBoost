package dev.uib.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.EnchantedCountIncreaseFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Добыча на метательном трезубце (сервер). Ванильный расчёт берёт зачарования у атакующего (владельца),
 * а трезубец в полёте у него в руке не находится. Поэтому, если убил брошенный трезубец,
 * берём уровень Добычи с самого трезубца (он копирует зачарования при броске, то есть только тогда,
 * когда сфера удачи была в хотбаре).
 */
@Mixin(EnchantedCountIncreaseFunction.class)
abstract class LootingTridentMixin {
    @Shadow
    private Holder<Enchantment> enchantment;

    @ModifyVariable(method = "run", at = @At("STORE"), ordinal = 0)
    private int uib$tridentLooting(int level, ItemStack itemStack, LootContext context) {
        Entity direct = context.getOptional(LootContextParams.DIRECT_ATTACKING_ENTITY);
        if (direct instanceof ThrownTrident trident) {
            int fromTrident = EnchantmentHelper.getItemEnchantmentLevel(this.enchantment, trident.getWeaponItem());
            return Math.max(level, fromTrident);
        }
        return level;
    }
}
