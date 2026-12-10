package dev.uib.mixin;

import dev.uib.XpBoost;
import net.minecraft.world.entity.projectile.ThrownExperienceBottle;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Пузырёк (ванильная бутылка опыта): орбы, которые он создаёт, не получают множитель. */
@Mixin(ThrownExperienceBottle.class)
public abstract class ThrownExperienceBottleMixin {
    @Inject(method = "onHit", at = @At("HEAD"))
    private void uib$onHitHead(HitResult result, CallbackInfo ci) {
        XpBoost.rawSpawn = true;
    }

    @Inject(method = "onHit", at = @At("RETURN"))
    private void uib$onHitTail(HitResult result, CallbackInfo ci) {
        XpBoost.rawSpawn = false;
    }
}
