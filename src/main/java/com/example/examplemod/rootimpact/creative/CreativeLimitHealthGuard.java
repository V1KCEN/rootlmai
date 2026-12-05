package com.example.examplemod.rootimpact.creative;

import com.example.examplemod.RootImpactConfig;
import com.example.examplemod.rootimpact.PlayerDataKeys;
import com.example.examplemod.rootimpact.lives.LivesState;
import com.example.examplemod.rootimpact.tagri.TagRiComponent;
import com.example.examplemod.rootimpact.tagri.TagRiTags;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Носитель Limited Creative при критическом здоровье (1 HP) автоматически переходит в Survival и не погибает.
 * <p>
 * Перехват выполняется в {@link LivingDamageEvent.Pre} (в самом конце цепочки, приоритет LOWEST): к этому моменту
 * брони, зачарования и эффекты уже учтены, а здоровье ещё не изменено. Если урон (с учётом поглощения) опускает
 * здоровье до 1 HP или ниже, урон обнуляется (смерти нет, жизнь не списывается), ограничение снимается,
 * режим меняется на Survival, бонус максимального здоровья Creative Limit удаляется, а игрок восстанавливается
 * до АКТУАЛЬНОГО максимума (другие бонусы здоровья сохраняются). Жизни Limited Lives устанавливаются
 * в {@code creativeLimitSurvivalLives} (по умолчанию 1).
 */
public class CreativeLimitHealthGuard {

    private static final float CRITICAL_HEALTH = 1.0F;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDamagePre(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.isCreative()) return;
        if (!CreativeLimitState.get().isLimited(player)) return;

        float damage = event.getNewDamage();
        if (damage <= 0.0F) return;

        float effective = Math.max(0.0F, damage - player.getAbsorptionAmount());
        if (player.getHealth() - effective > CRITICAL_HEALTH) return;

        event.setNewDamage(0.0F); // здоровье не падает ниже порога, смерти нет
        switchToSurvival(player);
    }

    private static void switchToSurvival(ServerPlayer player) {
        UUID id = player.getUUID();
        CreativeLimitState state = CreativeLimitState.get();

        // 1) Игрок больше не носитель Limited Creative (в том числе при режиме «ограничить всех» и при теге creative)
        state.setLimited(id, false);
        state.setExempt(id, true);
        disableTagLimited(player);

        // 2) Режим Survival; затем снимаем всё, что добавил Creative Limit (в том числе бонус максимального здоровья)
        player.setGameMode(GameType.SURVIVAL);
        CreativeLimitPlayerState.clear(player);

        // 3) Полное восстановление до актуального максимума (после удаления только бонуса Creative Limit)
        player.setHealth(player.getMaxHealth());

        // 4) Жизни Limited Lives; сам переход смертью не считается — жизнь не списывается
        LivesState lives = LivesState.get();
        lives.setLives(id, Math.min(RootImpactConfig.CREATIVE_LIMIT_SURVIVAL_LIVES.get(), lives.maxLives(id)));

        player.displayClientMessage(Component.literal("Критическое здоровье: вы возвращены в режим выживания."), true);
    }

    /** Снимает ограничение по тегу {@code creative}: убирает метку режима и сам тег с предметов игрока. */
    private static void disableTagLimited(ServerPlayer player) {
        player.getPersistentData().remove(PlayerDataKeys.TAG_CREATIVE_PREVIOUS_MODE);

        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.isEmpty()) continue;
            TagRiComponent component = stack.get(TagRiComponent.TAG_RI.get());
            if (component == null || !component.hasTag(TagRiTags.CREATIVE)) continue;

            List<String> remaining = new ArrayList<>(component.tags());
            remaining.remove(TagRiTags.CREATIVE);
            if (remaining.isEmpty()) {
                stack.remove(TagRiComponent.TAG_RI.get());
            } else {
                stack.set(TagRiComponent.TAG_RI.get(),
                        new TagRiComponent(remaining, component.gentleUses(), component.gentleMax()));
            }
        }
        player.inventoryMenu.broadcastChanges();
    }
}
