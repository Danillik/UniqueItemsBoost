package dev.uib;

import com.mojang.datafixers.util.Pair;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Сфера невидимки (только сервер): пока у игрока действует невидимость уровня II и выше (сфера выдаёт 255),
 * всем игрокам отправляются пустые слоты экипировки. Тогда броня и предметы в руках у него не рисуются.
 * Тело скрывает сама ванильная невидимость. Когда она заканчивается, отправляется настоящая экипировка.
 */
final class StealthHide {
    /** Уровень, с которого невидимость считается сферой (зелье даёт 0). */
    static final int MARK_AMPLIFIER = 1;
    private static final Set<UUID> HIDDEN = new HashSet<>();
    /** Кому мы выключили плащ (чтобы вернуть его, если он был включён до невидимки). */
    private static final Set<UUID> CAPE_OFF_BY_US = new HashSet<>();

    private StealthHide() {}

    static void reset() {
        HIDDEN.clear();
        CAPE_OFF_BY_US.clear();
    }

    static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            MobEffectInstance eff = p.getEffect(MobEffects.INVISIBILITY);
            boolean hide = eff != null && eff.getAmplifier() >= MARK_AMPLIFIER;
            if (hide) {
                HIDDEN.add(p.getUUID());
                // плащ: выключаем настройку модели, если он был включён; синхронизируется всем клиентам
                if (p.isModelPartShown(PlayerModelPart.CAPE)) {
                    p.setModelPart(PlayerModelPart.CAPE, false);
                    CAPE_OFF_BY_US.add(p.getUUID());
                }
                // отправляем каждый тик: ванильные обновления экипировки не должны показать броню на пару тиков
                send(p, emptyEquipment());
            } else if (HIDDEN.remove(p.getUUID())) {
                send(p, realEquipment(p));
                if (CAPE_OFF_BY_US.remove(p.getUUID())) {
                    p.setModelPart(PlayerModelPart.CAPE, true);
                }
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

    private static void send(ServerPlayer p, List<Pair<EquipmentSlot, ItemStack>> slots) {
        ClientboundSetEquipmentPacket packet = new ClientboundSetEquipmentPacket(p.getId(), slots);
        ServerLevel level = p.level();
        // всем, кто видит игрока (метод рассылки по трекерам: проверить имя в исходниках 26.3)
        level.getChunkSource().broadcast(p, packet);
        // и самому игроку, чтобы в третьем лице он тоже не видел своей брони
        p.connection.send(packet);
    }
}
