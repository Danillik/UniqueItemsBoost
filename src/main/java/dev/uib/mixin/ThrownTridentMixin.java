package dev.uib.mixin;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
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
 * Воспламенение на брошенном трезубце (сервер), как у стрел в ванили: если трезубец с Воспламенением
 * попал в сущность, она загорается на 5 секунд до нанесения урона (igniteForSeconds(5.0F)).
 * Срабатывает на любой сущности, в которую попал трезубец.
 */
@Mixin(ThrownTrident.class)
abstract class ThrownTridentMixin {
    @Inject(method = "onHitEntity", at = @At("HEAD"))
    private void uib$ignite(EntityHitResult hit, CallbackInfo ci) {
        ThrownTrident self = (ThrownTrident) (Object) this;
        if (!(self.level() instanceof ServerLevel level)) {
            return;
        }
        Holder<Enchantment> flame = level.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.FLAME);
        if (EnchantmentHelper.getItemEnchantmentLevel(flame, self.getWeaponItem()) > 0) {
            hit.getEntity().igniteForSeconds(5.0F);
        }
    }
}
