package dev.uib.mixin;

import dev.uib.VibrationNoise;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.GameEventTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Перехватываем игровые события сервера. Если событие входит в #minecraft:vibrations
 * (его детектит скалк-сенсор) и его вызвал игрок (или его снаряд), помечаем игрока как шумящего.
 *
 * Метод gameEvent объявлен в ServerLevel (а не в Level), поэтому миксин вешается на ServerLevel.
 */
@Mixin(ServerLevel.class)
public abstract class LevelMixin {

    @Inject(
            method = "gameEvent(Lnet/minecraft/core/Holder;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/level/gameevent/GameEvent$Context;)V",
            at = @At("HEAD"))
    private void uniqueitems$vibrationNoise(Holder<GameEvent> event, Vec3 pos, GameEvent.Context context, CallbackInfo ci) {
        ServerLevel level = (ServerLevel) (Object) this;
        if (!event.is(GameEventTags.VIBRATIONS)) return;

        Entity source = context.sourceEntity();
        ServerPlayer player = null;
        if (source instanceof ServerPlayer p) {
            player = p;
        } else if (source instanceof Projectile proj && proj.getOwner() instanceof ServerPlayer p) {
            player = p;
        }
        if (player != null) {
            VibrationNoise.mark(level.getServer(), player);
        }
    }
}
