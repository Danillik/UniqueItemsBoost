package dev.uib;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Серверный ускоритель датапака UniqueItems. */
public final class UniqueItemsBoost implements ModInitializer {
    public static final String MOD_ID = "uniqueitems_boost";
    public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(SphereIndex::tick);
        ServerTickEvents.END_SERVER_TICK.register(ExperienceRepair::tick);
        ServerTickEvents.END_SERVER_TICK.register(ExperienceExtract::tick);
        ServerTickEvents.END_SERVER_TICK.register(StealthHide::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            SphereIndex.reset();
            XpBoost.reset();
            StealthHide.reset();
        });
        LOG.info("UniqueItems Boost загружен: индекс сфер и теги uim.* включены");
    }
}
