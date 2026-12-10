package dev.uib;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.scores.ScoreHolder;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Сфера опыта в руке (x2 опыта, Починка в 2 раза эффективнее, стол и наковальня дешевле).
 * Все расчёты опыта идут от полного опыта (totalExperience), а не от прогресса внутри уровня.
 */
public final class XpBoost {
    static final String TAG_HAND = "uim.w.experience";
    static final String TAG_HOTBAR = "uim.b.experience";
    static final String OBJ_REQ = "uniqueitems.xp_req";
    static final String OBJ_EXT = "uniqueitems.xp_ext";
    static final String OBJ_MSG = "uniqueitems.xp_msg";
    static final int MSG_TICKS = 40;
    /** Очков на один пузырёк (бутылку) при извлечении. */
    public static final int BOTTLE_COST = 11;
    /** Шанс, что стол зачарований или наковальня не тратят опыт вовсе (сфера в руке). Заглушка, уточнить. */
    static final float FREE_SPEND_CHANCE = 0.2f;
    /** Стол и наковальня тратят 70% от обычного, то есть на 30% меньше. */
    static final double SPEND_FACTOR = 0.7;

    /** Игрок, который сейчас подбирает орб, и признак "пузырёк" для этого орба. */
    public static Player pickupPlayer;
    public static boolean pickupRaw;
    /** Идёт трата опыта стола или наковальни. */
    public static boolean spendingLevels;

    /** Дробный остаток множителя по игрокам (чтобы x2 не терял очки). */
    private static final Map<UUID, Double> REST = new HashMap<>();

    private XpBoost() {}

    public static void reset() {
        REST.clear();
        pickupPlayer = null;
        pickupRaw = false;
        spendingLevels = false;
    }

    static boolean has(Player p, String tag) {
        return p.entityTags().contains(tag);
    }

    /**
     * Орб создан ванильной колбой опыта (пузырьком): проверяем стек вызовов по имени класса,
     * без прямой ссылки на класс колбы (её пакет отличается между версиями).
     */
    public static boolean isFromBottle() {
        return StackWalker.getInstance().walk(s -> s.anyMatch(f -> f.getClassName().contains("ExperienceBottle")));
    }

    /** Множитель на получаемый опыт (вызывается из PlayerXpMixin). Пузырьки не умножаются. */
    public static int boost(Player p, int amount) {
        if (amount <= 0 || pickupRaw) return amount;
        double m = 1.0;
        if (has(p, TAG_HAND)) m *= 2.0;      // x2: сфера в руке
        if (has(p, TAG_HOTBAR)) m *= 1.5;    // x1.5: сфера в хотбаре; оба множителя перемножаются
        if (m == 1.0) return amount;
        double total = amount * m + REST.getOrDefault(p.getUUID(), 0.0);
        int give = (int) Math.floor(total);
        REST.put(p.getUUID(), total - give);
        return give;
    }

    // ---------------------------------------------------------------------
    // Кривая опыта (как в ванили): сколько очков нужно, чтобы пройти уровень
    // ---------------------------------------------------------------------

    /** Очков, нужных для перехода с уровня level на level + 1. */
    public static int needFor(int level) {
        if (level >= 30) return 112 + (level - 30) * 9;
        if (level >= 15) return 37 + (level - 15) * 5;
        return 7 + level * 2;
    }

    /** Всего очков, чтобы набрать уровень level с нуля. */
    public static long totalTo(int level) {
        long t = 0;
        for (int i = 0; i < level; i++) t += needFor(i);
        return t;
    }

    /**
     * Ставит игроку ровно total очков опыта: уровень, прогресс и полный опыт пересчитываются
     * из суммы, без накопления ошибок float (ванильный giveExperiencePoints при списании
     * через уровни теряет точность и "съезжает" кривую).
     */
    public static void setTotalXp(Player p, long total) {
        long t = Math.max(0, Math.min(total, Integer.MAX_VALUE));
        int level = 0;
        while (totalTo(level + 1) <= t) level++;
        long base = totalTo(level);
        p.experienceLevel = level;
        p.experienceProgress = (float) ((t - base) / (double) needFor(level));
        p.totalExperience = (int) t;
    }

    // ---------------------------------------------------------------------
    // Извлечение опыта в пузырьки (Shift+ПКМ с бутылками в руке)
    // ---------------------------------------------------------------------

    /**
     * Датапак запросил извлечение want бутылок (1 или "все"). Берём не больше, чем есть
     * стеклянных бутылок в основной руке и чем хватает полного опыта.
     */
    static void extractBottles(Player p, int want) {
        ItemStack hand = p.getOffhandItem();
        if (!hand.is(Items.GLASS_BOTTLE)) return;
        int n = Math.min(want, hand.getCount());
        n = Math.min(n, p.totalExperience / BOTTLE_COST);
        if (n <= 0) {
            showNoXp(p);
            return;
        }
        setTotalXp(p, p.totalExperience - (long) BOTTLE_COST * n);
        hand.shrink(n);
        ItemStack bottles = new ItemStack(Items.EXPERIENCE_BOTTLE, n);
        p.getInventory().add(bottles);
        if (!bottles.isEmpty() && p.level() instanceof ServerLevel level) {
            level.addFreshEntity(new ItemEntity(level, p.getX(), p.getY(), p.getZ(), bottles));
        }
    }

    // ---------------------------------------------------------------------
    // Починка
    // ---------------------------------------------------------------------

    /**
     * Починка со сферой в руке: как в ванили (надетая броня и предметы в руках), но 4 прочности за очко.
     * Вызывается перед ванильной починкой. Если прочность осталась, а очки кончились, ванильная часть ничего не чинит.
     * Возвращает опыт, который остался после починки.
     */
    public static int mendEquipped(int amount) {
        Player p = pickupPlayer;
        if (p == null || amount <= 0 || pickupRaw || !has(p, TAG_HAND)) return amount;
        Holder<Enchantment> mending = mending(p);
        int budget = amount * 4;
        int spent = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack s = p.getItemBySlot(slot);
            if (s.isEmpty() || !s.isDamaged()) continue;
            if (EnchantmentHelper.getItemEnchantmentLevel(mending, s) <= 0) continue;
            int r = Math.min(budget, s.getDamageValue());
            s.setDamageValue(s.getDamageValue() - r);
            budget -= r;
            spent += r;
            if (budget <= 0) break;
        }
        return amount - (spent + 3) / 4;
    }

    /** Стол зачарований и наковальня со сферой в руке: 30% меньше опыта, с шансом не тратить вовсе. */
    public static int levelSpend(Player p, int amount) {
        if (!spendingLevels || amount >= 0 || !has(p, TAG_HAND)) return amount;
        if (p.getRandom().nextFloat() < FREE_SPEND_CHANCE) return 0;
        return (int) Math.round(amount * SPEND_FACTOR);
    }

    /** Опытный ремонт: предмет в основной руке, 1 очко = 2 прочности (Shift: сколько хватит). */
    static void repairMain(Player p, boolean full) {
        var off = p.getMainHandItem();
        if (off.isEmpty() || !off.isDamageableItem() || !off.isDamaged()) return;
        int points = p.totalExperience;
        if (points <= 0) {
            showNoXp(p);
            return;
        }
        int dmg = off.getDamageValue();
        int r = Math.min(dmg, full ? points * 2 : 2);
        int cost = (r + 1) / 2;
        off.setDamageValue(dmg - r);
        setTotalXp(p, points - cost);
    }

    static void showNoXp(Player p) {
        if (!(p.level() instanceof ServerLevel level)) return;
        MinecraftServer server = level.getServer();
        var sb = server.getScoreboard();
        var obj = sb.getObjective(OBJ_MSG);
        if (obj == null) return;
        sb.getOrCreatePlayerScore(ScoreHolder.forNameOnly(p.getScoreboardName()), obj).set(MSG_TICKS);
    }

    private static Holder<Enchantment> mending(Player p) {
        return p.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.MENDING);
    }
}
