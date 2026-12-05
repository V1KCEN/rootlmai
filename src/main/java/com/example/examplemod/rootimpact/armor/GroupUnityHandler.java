package com.example.examplemod.rootimpact.armor;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Групповой бонус «единство» (M4): игроки с одинаковой визуальной символикой в радиусе 30 блоков.
 * <ul>
 *   <li><b>Броня:</b> 3/4 кожаной брони, все надетые кожаные элементы окрашены в ОДИН И ТОТ ЖЕ цвет
 *       (сравнивается точное значение RGB; неокрашенная кожа не считается).</li>
 *   <li><b>Щиты:</b> щит в руке с оформлением (цвет и/или узоры), совпадающим полностью: основной цвет, состав и порядок узоров.</li>
 *   <li>Группа — минимум 3 игрока: игрок X и ещё двое в радиусе 30 блоков от него. Бонус получает X и все эти игроки.</li>
 *   <li>Броня ИЛИ щиты совпадают: Регенерация I. Совпадают И броня, И щиты у одной и той же группы: Регенерация II + Сопротивление I.</li>
 * </ul>
 * Проверка идёт на сервере раз в секунду (20 тиков) по игрокам одного измерения. Эффекты пассивные (без частиц) и
 * продлеваются так, чтобы естественный темп регенерации не ускорялся: длительность 120 тиков, продление при остатке
 * не более 20. При потере условий добавленные эффекты снимаются.
 */
public class GroupUnityHandler {

    private static final double RADIUS_SQ = 30.0D * 30.0D;
    private static final int CHECK_INTERVAL = 20;
    private static final int EFFECT_TICKS = 120;
    private static final int REFRESH_REMAINING = 20;

    /** Что мы выдали игроку: 1 = Регенерация I, 2 = Регенерация II + Сопротивление I. */
    private final Map<UUID, Integer> granted = new HashMap<>();

    private record ShieldSig(DyeColor base, BannerPatternLayers layers) {
    }

    private record Candidate(ServerPlayer player, Integer armorColor, ShieldSig shield) {
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_INTERVAL != 0) return;

        List<ServerPlayer> online = server.getPlayerList().getPlayers();
        Map<UUID, Integer> levels = new HashMap<>();

        if (online.size() >= 3) {
            // Кандидаты по измерениям (расстояние имеет смысл только внутри одного измерения)
            Map<Object, List<Candidate>> byDimension = new HashMap<>();
            for (ServerPlayer player : online) {
                if (!player.isAlive() || player.isSpectator()) continue;
                Integer color = leatherColor(player);
                ShieldSig shield = shieldSignature(player);
                if (color == null && shield == null) continue;
                byDimension.computeIfAbsent(player.level().dimension(), k -> new ArrayList<>())
                        .add(new Candidate(player, color, shield));
            }
            for (List<Candidate> candidates : byDimension.values()) {
                if (candidates.size() >= 3) {
                    evaluate(candidates, levels);
                }
            }
        }

        // Применяем и снимаем эффекты
        Set<UUID> handled = new HashSet<>();
        for (ServerPlayer player : online) {
            int level = levels.getOrDefault(player.getUUID(), 0);
            int previous = granted.getOrDefault(player.getUUID(), 0);
            if (previous > level) {
                revoke(player, previous, level);
            }
            if (level > 0) {
                apply(player, level);
                granted.put(player.getUUID(), level);
            } else {
                granted.remove(player.getUUID());
            }
            handled.add(player.getUUID());
        }
        granted.keySet().retainAll(handled); // игроки, вышедшие с сервера
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        granted.remove(event.getEntity().getUUID());
    }

    // ---------------------------------------------------------------------
    // Оценка групп
    // ---------------------------------------------------------------------

    private static void evaluate(List<Candidate> candidates, Map<UUID, Integer> levels) {
        // Уровень 2: совпадают и броня, и щиты
        Map<List<Object>, List<Candidate>> both = new HashMap<>();
        // Уровень 1: совпадает только броня / только щиты
        Map<Integer, List<Candidate>> byArmor = new HashMap<>();
        Map<ShieldSig, List<Candidate>> byShield = new HashMap<>();

        for (Candidate c : candidates) {
            if (c.armorColor() != null) byArmor.computeIfAbsent(c.armorColor(), k -> new ArrayList<>()).add(c);
            if (c.shield() != null) byShield.computeIfAbsent(c.shield(), k -> new ArrayList<>()).add(c);
            if (c.armorColor() != null && c.shield() != null) {
                both.computeIfAbsent(List.of(c.armorColor(), c.shield()), k -> new ArrayList<>()).add(c);
            }
        }

        for (List<Candidate> group : both.values()) {
            for (UUID id : qualifying(group)) levels.put(id, 2);
        }
        for (List<Candidate> group : byArmor.values()) {
            for (UUID id : qualifying(group)) levels.merge(id, 1, Math::max);
        }
        for (List<Candidate> group : byShield.values()) {
            for (UUID id : qualifying(group)) levels.merge(id, 1, Math::max);
        }
    }

    /**
     * Игроки, которым положен бонус: каждый игрок X, у которого в радиусе 30 блоков есть минимум двое других
     * участников группы, и все эти двое (бонус получают все подходящие участники, а не только X).
     */
    private static Set<UUID> qualifying(List<Candidate> group) {
        Set<UUID> result = new HashSet<>();
        if (group.size() < 3) return result;

        for (Candidate x : group) {
            List<Candidate> near = new ArrayList<>();
            for (Candidate other : group) {
                if (other != x && other.player().distanceToSqr(x.player()) <= RADIUS_SQ) {
                    near.add(other);
                }
            }
            if (near.size() >= 2) {
                result.add(x.player().getUUID());
                for (Candidate n : near) result.add(n.player().getUUID());
            }
        }
        return result;
    }

    // ---------------------------------------------------------------------
    // Сигнатуры экипировки
    // ---------------------------------------------------------------------

    /** Общий RGB окрашенной кожаной брони (3/4 или 4/4 и все надетые элементы одного цвета), иначе null. */
    private static Integer leatherColor(Player player) {
        if (ArmorSet.LEATHER.tier(player) < 3) return null;

        Integer color = null;
        for (net.minecraft.world.item.Item piece : ArmorSet.LEATHER.pieces()) {
            for (ItemStack worn : player.getArmorSlots()) {
                if (!worn.is(piece)) continue;
                DyedItemColor dyed = worn.get(DataComponents.DYED_COLOR);
                if (dyed == null) return null;          // неокрашенная кожа не считается
                if (color == null) {
                    color = dyed.rgb();
                } else if (color != dyed.rgb()) {
                    return null;                        // разные цвета/оттенки
                }
            }
        }
        return color;
    }

    /** Оформление щита в руке (цвет + узоры); null, если щита с оформлением нет. */
    private static ShieldSig shieldSignature(Player player) {
        ShieldSig main = shieldSignature(player.getMainHandItem());
        return main != null ? main : shieldSignature(player.getOffhandItem());
    }

    private static ShieldSig shieldSignature(ItemStack stack) {
        if (!stack.is(Items.SHIELD)) return null;
        DyeColor base = stack.get(DataComponents.BASE_COLOR);
        BannerPatternLayers layers = stack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
        if (base == null && layers.layers().isEmpty()) return null; // обычный щит без оформления
        return new ShieldSig(base, layers);
    }

    // ---------------------------------------------------------------------
    // Эффекты
    // ---------------------------------------------------------------------

    private static void apply(ServerPlayer player, int level) {
        applyEffect(player, MobEffects.REGENERATION, level == 2 ? 1 : 0);
        if (level == 2) {
            applyEffect(player, MobEffects.DAMAGE_RESISTANCE, 0);
        }
    }

    private static void applyEffect(ServerPlayer player, net.minecraft.core.Holder<MobEffect> effect, int amplifier) {
        MobEffectInstance current = player.getEffect(effect);
        if (current != null) {
            if (current.getAmplifier() > amplifier) return;   // более сильный чужой эффект не трогаем
            if (current.getAmplifier() == amplifier && current.getDuration() > REFRESH_REMAINING) return;
        }
        player.addEffect(new MobEffectInstance(effect, EFFECT_TICKS, amplifier, false, false, true));
    }

    /** Снимает выданные нами эффекты при понижении/потере группового бонуса. */
    private static void revoke(ServerPlayer player, int previous, int now) {
        removeOurs(player, MobEffects.REGENERATION, previous == 2 ? 1 : 0);
        if (previous == 2) {
            removeOurs(player, MobEffects.DAMAGE_RESISTANCE, 0);
        }
    }

    private static void removeOurs(ServerPlayer player, net.minecraft.core.Holder<MobEffect> effect, int amplifier) {
        MobEffectInstance current = player.getEffect(effect);
        // Снимаем только эффект с нашим уровнем и короткой длительностью (не долгое зелье игрока)
        if (current != null && current.getAmplifier() == amplifier && current.getDuration() <= EFFECT_TICKS) {
            player.removeEffect(effect);
        }
    }
}
