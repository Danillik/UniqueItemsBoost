package dev.uib.mixin;

import dev.uib.XpBoost;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Нажатие на зачарование в столе: пока оно идёт, траты уровней считаются как траты стола.
 * clickMenuButton возвращает boolean, поэтому колбэки типа CallbackInfoReturnable<Boolean>.
 */
@Mixin(EnchantmentMenu.class)
public abstract class EnchantingMenuMixin {
    @Inject(method = "clickMenuButton", at = @At("HEAD"))
    private void uib$clickHead(CallbackInfoReturnable<Boolean> cir) {
        XpBoost.spendingLevels = true;
    }

    @Inject(method = "clickMenuButton", at = @At("RETURN"))
    private void uib$clickTail(CallbackInfoReturnable<Boolean> cir) {
        XpBoost.spendingLevels = false;
    }
}
