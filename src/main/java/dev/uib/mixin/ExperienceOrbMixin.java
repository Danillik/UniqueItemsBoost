package dev.uib.mixin;

import dev.uib.XpBoost;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Орб опыта: помечаем пузырьки (орбы от ванильной бутылки) и даём сфере в руке
 * тратить опыт на починку инвентаря перед ванильной починкой.
 */
@Mixin(ExperienceOrb.class)
public abstract class ExperienceOrbMixin {
    @Unique
    private boolean uib$raw;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void uib$init(CallbackInfo ci) {
        this.uib$raw = XpBoost.rawSpawn;
    }

    @Inject(method = "playerTouch", at = @At("HEAD"))
    private void uib$touchHead(Player player, CallbackInfo ci) {
        XpBoost.pickupPlayer = player;
        XpBoost.pickupRaw = this.uib$raw;
    }

    @Inject(method = "playerTouch", at = @At("RETURN"))
    private void uib$touchTail(Player player, CallbackInfo ci) {
        XpBoost.pickupPlayer = null;
        XpBoost.pickupRaw = false;
    }

    @ModifyVariable(method = "repairPlayerItems", at = @At("HEAD"), argsOnly = true)
    private static int uib$mendInventory(int amount) {
        return XpBoost.mendInventory(amount);
    }
}
