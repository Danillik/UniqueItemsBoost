package dev.uib.mixin;

import dev.uib.XpBoost;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Множитель опыта (giveExperiencePoints) и скидка стола и наковальни (giveExperienceLevels). */
@Mixin(Player.class)
public abstract class PlayerXpMixin {
    @ModifyVariable(method = "giveExperiencePoints", at = @At("HEAD"), argsOnly = true)
    private int uib$boostXp(int amount) {
        return XpBoost.boost((Player) (Object) this, amount);
    }

    @ModifyVariable(method = "giveExperienceLevels", at = @At("HEAD"), argsOnly = true)
    private int uib$levelSpend(int amount) {
        return XpBoost.levelSpend((Player) (Object) this, amount);
    }
}
