package dev.uib;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ReadOnlyScoreInfo;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Раз в тик (в конце тика) делает ОДИН проход по инвентарю каждого игрока и ставит теги:
 *   uim.active          - у игрока есть что обрабатывать (предмет UniqueItems, таймер или недавняя активность);
 *   uim.m.<сфера>       - сфера в основной руке      (weapon.mainhand)
 *   uim.o.<сфера>       - сфера во второй руке       (weapon.offhand)
 *   uim.w.<сфера>       - сфера в любой руке         (weapon.*)
 *   uim.b.<сфера>       - сфера в хотбаре            (hotbar.*)
 *   uim.c.<сфера>       - сфера в слотах 0..35       (container.*)
 * Также каждый тик выставляет "пульс" #uim_t / #uim_f в uniqueitems.tmp: по нему оптимизированный
 * датапак понимает, что мод работает (без мода он сам откатывается на оригинальную логику).
 */
final class SphereIndex {
    private static final String ROOT_KEY = "unique_items";
    private static final String TAG_PREFIX = "uim.";
    private static final String ACTIVE = "uim.active";
    /** Сколько тиков игрок остаётся "активным" после потери последней сферы (нужно, чтобы датапак успел снять баффы). */
    private static final int GRACE_TICKS = 60;
    private static final int SCORE_CHECK_INTERVAL = 5;
    private static final int REFRESH_OBJECTIVES_INTERVAL = 200;

    /** dummy-цели датапака, значение которых остаётся ненулевым навсегда и не говорит о таймере. */
    private static final Set<String> NOT_TIMERS = Set.of(
            "uniqueitems.tmp", "uniqueitems.food_prev", "uniqueitems.sat_prev", "uniqueitems.mig",
            "uniqueitems.pid", "uniqueitems.proj_t", "uniqueitems.grow_s", "uniqueitems.autosmelt",
            "uniqueitems.ui_g");
    private static final String[] SPHERES = {
            "archer", "blast", "depth", "echo", "experience", "farmer", "feather", "fire", "luck",
            "mobility", "satiety", "shooter", "stealth", "teleport", "wind", "worker" };
    private static final List<String> ALL_TAGS = buildAllTags();

    private static List<String> buildAllTags() {
        List<String> l = new ArrayList<>();
        l.add(ACTIVE);
        for (String scope : new String[] {"m", "o", "w", "b", "c"}) {
            for (String s : SPHERES) l.add(TAG_PREFIX + scope + "." + s);
        }
        return l;
    }

    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

    private static final class State {
        final Set<String> applied = new HashSet<>();
        int grace;
        boolean scoreActive = true;
        boolean initialized;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final List<Objective> TIMERS = new ArrayList<>();

    private SphereIndex() {}

    static void reset() {
        STATES.clear();
        TIMERS.clear();
    }

    static void tick(MinecraftServer server) {
        Scoreboard sb = server.getScoreboard();
        int now = server.getTickCount();

        if (now % REFRESH_OBJECTIVES_INTERVAL == 1 || TIMERS.isEmpty()) {
            refreshTimers(sb);
        }
        heartbeat(sb);

        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        for (ServerPlayer p : players) {
            update(p, sb, now);
        }
        if (now % 100 == 0) {
            Set<UUID> online = new HashSet<>();
            for (ServerPlayer p : players) online.add(p.getUUID());
            STATES.keySet().retainAll(online);
        }
    }

    private static void refreshTimers(Scoreboard sb) {
        TIMERS.clear();
        for (Objective o : sb.getObjectives()) {
            String name = o.getName();
            if (name.startsWith("uniqueitems.") && o.getCriteria() == ObjectiveCriteria.DUMMY
                    && !NOT_TIMERS.contains(name)) {
                TIMERS.add(o);
            }
        }
    }

    private static void heartbeat(Scoreboard sb) {
        Objective tmp = sb.getObjective("uniqueitems.tmp");
        if (tmp == null) return;
        sb.getOrCreatePlayerScore(ScoreHolder.forNameOnly("#uim_t"), tmp).set(1);
        sb.getOrCreatePlayerScore(ScoreHolder.forNameOnly("#uim_f"), tmp).set(1);
    }

    private static void update(ServerPlayer p, Scoreboard sb, int now) {
        State st = STATES.computeIfAbsent(p.getUUID(), id -> new State());
        if (!st.initialized) {
            // теги сохраняются в данных игрока: после рестарта чистим устаревшие uim.*
            for (String t : ALL_TAGS) p.removeTag(t);
            st.initialized = true;
        }

        Set<String> want = new HashSet<>();
        boolean marked = false;

        ItemStack main = p.getMainHandItem();
        ItemStack off = p.getOffhandItem();
        marked |= addHand(want, "m", main);
        marked |= addHand(want, "o", off);

        Inventory inv = p.getInventory();
        int size = Math.min(36, inv.getContainerSize());
        for (int i = 0; i < size; i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty()) continue;
            CustomData cd = s.get(DataComponents.CUSTOM_DATA);
            if (cd == null) continue;
            CompoundTag root = cd.copyTag();
            if (root.get(ROOT_KEY) == null) continue;
            marked = true;
            String sphere = sphereOf(root);
            if (sphere != null) {
                want.add(TAG_PREFIX + "c." + sphere);
                if (i < 9) want.add(TAG_PREFIX + "b." + sphere);
            }
        }
        if (!marked) {
            for (EquipmentSlot slot : ARMOR) {
                ItemStack s = p.getItemBySlot(slot);
                if (hasMarker(s)) { marked = true; break; }
            }
        }

        boolean active = marked;
        if (!active && (now + (p.getId() & 7)) % SCORE_CHECK_INTERVAL == 0) {
            st.scoreActive = timersRunning(sb, p);
        }
        if (!active) active = st.scoreActive;
        if (active) st.grace = GRACE_TICKS; else if (st.grace > 0) st.grace--;
        if (st.grace > 0) want.add(ACTIVE);

        if (!st.applied.equals(want)) {
            for (String t : st.applied) if (!want.contains(t)) p.removeTag(t);
            for (String t : want) if (!st.applied.contains(t)) p.addTag(t);
            st.applied.clear();
            st.applied.addAll(want);
        }
    }

    private static boolean addHand(Set<String> want, String scope, ItemStack s) {
        if (s.isEmpty()) return false;
        CustomData cd = s.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return false;
        CompoundTag root = cd.copyTag();
        if (root.get(ROOT_KEY) == null) return false;
        String sphere = sphereOf(root);
        if (sphere != null) {
            want.add(TAG_PREFIX + scope + "." + sphere);
            want.add(TAG_PREFIX + "w." + sphere);
        }
        return true;
    }

    private static boolean hasMarker(ItemStack s) {
        if (s.isEmpty()) return false;
        CustomData cd = s.get(DataComponents.CUSTOM_DATA);
        return cd != null && cd.copyTag().get(ROOT_KEY) != null;
    }

    private static String sphereOf(CompoundTag root) {
        return root.getCompound(ROOT_KEY).flatMap(c -> c.getString("sphere")).orElse(null);
    }

    private static boolean timersRunning(Scoreboard sb, ServerPlayer p) {
        ReadOnlyScoreInfo mig = null;
        Objective migObj = sb.getObjective("uniqueitems.mig");
        if (migObj != null) mig = sb.getPlayerScoreInfo(p, migObj);
        // одноразовая миграция старых предметов ещё не выполнялась: игрок должен попасть в тик
        if (migObj != null && (mig == null || mig.value() != 1)) return true;
        for (Objective o : TIMERS) {
            ReadOnlyScoreInfo info = sb.getPlayerScoreInfo(p, o);
            if (info != null && info.value() > 0) return true;
        }
        return false;
    }
}
