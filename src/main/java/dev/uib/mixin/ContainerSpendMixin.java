package dev.uib.mixin;

import dev.uib.XpBoost;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Клик по слоту наковальни: пока он идёт, траты уровней считаются как траты наковальни. */
@Mixin(AbstractContainerMenu.class)
public abstract class ContainerSpendMixin {
    @Inject(method = "clicked", at = @At("HEAD"))
    private void uib$clickHead(CallbackInfo ci) {
        if ((Object) this instanceof AnvilMenu) XpBoost.spendingLevels = true;
    }

    @Inject(method = "clicked", at = @At("RETURN"))
    private void uib$clickTail(CallbackInfo ci) {
        XpBoost.spendingLevels = false;
    }
}
