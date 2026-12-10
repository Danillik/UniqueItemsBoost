package dev.uib.mixin;

import dev.uib.XpBoost;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Нажатие на зачарование в столе: пока оно идёт, траты уровней считаются как траты стола. */
@Mixin(EnchantmentMenu.class)
public abstract class EnchantingMenuMixin {
    @Inject(method = "clickMenuButton", at = @At("HEAD"))
    private void uib$clickHead(CallbackInfo ci) {
        XpBoost.spendingLevels = true;
    }

    @Inject(method = "clickMenuButton", at = @At("RETURN"))
    private void uib$clickTail(CallbackInfo ci) {
        XpBoost.spendingLevels = false;
    }
}
