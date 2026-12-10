package dev.uib;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;

/**
 * Ставит датапаку флаг шума сферы эха: uniqueitems.e_vib = 1.
 * Вызывается миксином на каждое игровое событие из тега #minecraft:vibrations,
 * то есть ровно на то, что детектит скалк-сенсор.
 */
public final class VibrationNoise {
    private static final String OBJECTIVE = "uniqueitems.e_vib";

    private VibrationNoise() {}

    public static void mark(MinecraftServer server, ServerPlayer player) {
        Scoreboard sb = server.getScoreboard();
        Objective obj = sb.getObjective(OBJECTIVE);
        if (obj == null) return; // датапак ещё не загрузил load-функцию
        sb.getOrCreatePlayerScore(ScoreHolder.forNameOnly(player.getScoreboardName()), obj).set(1);
    }
}
