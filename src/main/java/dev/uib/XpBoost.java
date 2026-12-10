package dev.uib;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Сфера опыта: множители получаемого опыта и починка из инвентаря (сфера в руке).
 * Датапак видит состояние по тегам uim.* (см. SphereIndex), этот класс только считает.
 *
 * Поток: орб подбирают -> ExperienceOrbMixin выставляет pickupPlayer / pickupRaw ->
 * PlayerXpMixin умножает опыт, ExperienceOrbMixin тратит опыт на починку инвентаря.
 * Пузырьки ванильной бутылки (pickupRaw) множитель не получают.
 */
final class XpBoost {
    static final String TAG_HAND = "uim.w.experience";
    static final String TAG_HOTBAR = "uim.b.experience";
    static final String OBJ_REQ = "uniqueitems.xp_req";
    static final String OBJ_MSG = "uniqueitems.xp_msg";
    static final int MSG_TICKS = 40;

    /** Пока бутылка (ванильный пузырёк) бросает орбы, их не множим. */
    static boolean rawSpawn;
    /** Игрок, который сейчас подбирает орб, и признак "пузырёк" для этого орба. */
    static Player pickupPlayer;
    static boolean pickupRaw;

    /** Дробный остаток множителя по игрокам (чтобы x1.5 не терял очки). */
    private static final Map<UUID, Double> REST = new HashMap<>();

    private XpBoost() {}

    static void reset() {
        REST.clear();
        rawSpawn = false;
        pickupPlayer = null;
        pickupRaw = false;
    }

    static boolean has(Player p, String tag) {
        return p.entityTags().contains(tag);
    }

    /** Вызывается из PlayerXpMixin для каждого начисления опыта. */
    static int boost(Player p, int amount) {
        if (amount <= 0 || pickupRaw) return amount;
        double m = 1.0;
        if (has(p, TAG_HAND)) m *= 2.0;      // x2: сфера в любой руке
        if (has(p, TAG_HOTBAR)) m *= 1.5;    // x1.5: сфера в хотбаре; оба бафа перемножаются
        if (m == 1.0) return amount;
        double total = amount * m + REST.getOrDefault(p.getUUID(), 0.0);
        int give = (int) Math.floor(total);
        REST.put(p.getUUID(), total - give);
        return give;
    }

    /**
     * Вызывается из ExperienceOrb.repairPlayerItems перед ванильной починкой:
     * сфера в руке -> опыт тратится на все предметы с Починкой в инвентаре (2 прочности за очко).
     * Возвращает опыт, который остался после починки инвентаря.
     */
    static int mendInventory(int amount) {
        Player p = pickupPlayer;
        if (p == null || amount <= 0 || pickupRaw || !has(p, TAG_HAND)) return amount;
        Holder<Enchantment> mending = p.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.MENDING);
        int budget = amount * 2;
        int spentDurability = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize() && budget > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty() || !s.isDamaged()) continue;
            if (EnchantmentHelper.getItemEnchantmentLevel(mending, s) <= 0) continue;
            int r = Math.min(budget, s.getDamageValue());
            s.setDamageValue(s.getDamageValue() - r);
            budget -= r;
            spentDurability += r;
        }
        return amount - (spentDurability + 1) / 2;
    }

    /** Опытный ремонт: предмет во второй руке, 1 очко = 2 прочности (Shift: сколько хватит). */
    static void repairOffhand(Player p, boolean full) {
        ItemStack off = p.getOffhandItem();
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
        p.giveExperiencePoints(-cost); // отрицательное значение: списание очков (проверить в игре)
    }

    static void showNoXp(Player p) {
        if (!(p.level() instanceof ServerLevel level)) return;
        MinecraftServer server = level.getServer();
        var sb = server.getScoreboard();
        var obj = sb.getObjective(OBJ_MSG);
        if (obj == null) return;
        sb.getOrCreatePlayerScore(net.minecraft.world.scores.ScoreHolder.forNameOnly(p.getScoreboardName()), obj)
                .set(MSG_TICKS);
    }
}
