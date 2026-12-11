package dev.uib.mixin;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Воспламенение на брошенном трезубце (сервер): цель, в которую попал трезубец с Воспламенением,
 * загорается на 5 секунд, как стрела с Воспламенением I. Эндермены не загораются, как в ванили.
 */
@Mixin(ThrownTrident.class)
abstract class ThrownTridentMixin {
    private static final int FIRE_TICKS = 100;

    @Inject(method = "onHitEntity", at = @At("TAIL"))
    private void uib$ignite(EntityHitResult hit, CallbackInfo ci) {
        ThrownTrident self = (ThrownTrident) (Object) this;
        if (!(self.level() instanceof ServerLevel level)) {
            return;
        }
        Entity target = hit.getEntity();
        if (target.getType() == EntityTypes.ENDERMAN) {
            return;
        }
        Holder<Enchantment> flame = level.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.FLAME);
        if (EnchantmentHelper.getItemEnchantmentLevel(flame, self.getWeaponItem()) > 0) {
            target.setRemainingFireTicks(FIRE_TICKS);
        }
    }
}
