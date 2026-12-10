package dev.uib;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ReadOnlyScoreInfo;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;

/** Раз в тик обрабатывает запросы "Опытного ремонта" от датапака (uniqueitems.xp_req). */
final class ExperienceRepair {
    private ExperienceRepair() {}

    static void tick(MinecraftServer server) {
        Scoreboard sb = server.getScoreboard();
        Objective req = sb.getObjective(XpBoost.OBJ_REQ);
        if (req == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ReadOnlyScoreInfo info = sb.getPlayerScoreInfo(p, req);
            if (info == null || info.value() == 0) continue;
            boolean full = info.value() == 2;
            sb.getOrCreatePlayerScore(ScoreHolder.forNameOnly(p.getScoreboardName()), req).set(0);
            XpBoost.repairOffhand(p, full);
        }
    }
}
