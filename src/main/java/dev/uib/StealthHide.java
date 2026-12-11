package dev.uib;

import com.mojang.datafixers.util.Pair;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Сфера невидимки (только сервер): пока у игрока действует невидимость уровня 255 (только её выдаёт сфера невидимки),
 * всем игрокам отправляются пустые слоты экипировки. Тогда броня и предметы в руках у него не рисуются.
 * Тело скрывает сама ванильная невидимость. Когда она заканчивается, отправляется настоящая экипировка.
 */
final class StealthHide {
    /** Уровень невидимости, который даёт сфера невидимки (255). Зелье и другие уровни не скрывают предметы. */
    static final int MARK_AMPLIFIER = 255;
    private static final Set<UUID> HIDDEN = new HashSet<>();

    private StealthHide() {}

    static void reset() {
        HIDDEN.clear();
    }

    static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            MobEffectInstance eff = p.getEffect(MobEffects.INVISIBILITY);
            boolean hide = eff != null && eff.getAmplifier() == MARK_AMPLIFIER;
            if (hide) {
                HIDDEN.add(p.getUUID());
                // отправляем каждый тик: ванильные обновления экипировки не должны показать броню на пару тиков
                send(server, p, emptyEquipment());
            } else if (HIDDEN.remove(p.getUUID())) {
                send(server, p, realEquipment(p));
            }
        }
    }

    private static List<Pair<EquipmentSlot, ItemStack>> emptyEquipment() {
        List<Pair<EquipmentSlot, ItemStack>> list = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            list.add(Pair.of(slot, ItemStack.EMPTY));
        }
        return list;
    }

    private static List<Pair<EquipmentSlot, ItemStack>> realEquipment(ServerPlayer p) {
        List<Pair<EquipmentSlot, ItemStack>> list = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            list.add(Pair.of(slot, p.getItemBySlot(slot).copy()));
        }
        return list;
    }

    private static void send(MinecraftServer server, ServerPlayer p, List<Pair<EquipmentSlot, ItemStack>> slots) {
        ClientboundSetEquipmentPacket packet = new ClientboundSetEquipmentPacket(p.getId(), slots);
        ServerLevel level = p.level();
        // всем игрокам в том же измерении (без зависимости от имени метода рассылки по трекерам)
        for (ServerPlayer other : server.getPlayerList().getPlayers()) {
            if (other.level() == level) {
                other.connection.send(packet);
            }
        }
    }
}
