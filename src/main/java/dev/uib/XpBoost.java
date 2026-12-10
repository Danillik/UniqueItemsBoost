package dev.uib;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.scores.ScoreHolder;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Сфера опыта в руке (x2 опыта, Починка в 2 раза эффективнее, стол и наковальня дешевле).
 * Датапак видит состояние по тегам uim.* (см. SphereIndex), этот класс только считает.
 */
public final class XpBoost {
    static final String TAG_HAND = "uim.w.experience";
    static final String TAG_HOTBAR = "uim.b.experience";
    static final String OBJ_REQ = "uniqueitems.xp_req";
    static final String OBJ_MSG = "uniqueitems.xp_msg";
    static final String OBJ_COST = "uniqueitems.xp_cost";
    static final int MSG_TICKS = 40;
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

    /** Опытный ремонт: предмет во второй руке, 1 очко = 2 прочности (Shift: сколько хватит). */
    static void repairOffhand(Player p, boolean full) {
        var off = p.getOffhandItem();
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
        // Списание очков делает датапак (experience/spend): он читает uniqueitems.xp_cost на следующем тике
        setCost(p, cost);
    }

    static void setCost(Player p, int cost) {
        if (!(p.level() instanceof ServerLevel level)) return;
        var sb = level.getServer().getScoreboard();
        var obj = sb.getObjective(OBJ_COST);
        if (obj == null) return;
        sb.getOrCreatePlayerScore(ScoreHolder.forNameOnly(p.getScoreboardName()), obj).set(cost);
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
