package com.example.examplemod.rootimpact.tagri;

import com.example.examplemod.rootimpact.PlayerDataKeys;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Тег {@code creative}: пока в инвентаре есть хотя бы один предмет с этим тегом, игрок находится в ограниченном
 * креативе (режим Creative + ограничения {@code CreativeLimit}); когда последний такой предмет пропадает —
 * игрок возвращается в тот режим, в котором был до активации.
 * <ul>
 *   <li>Проверяются все 41 слот {@link Inventory}: основные, броня и вторая рука.</li>
 *   <li>Исходный режим хранится в {@code getPersistentData()} игрока (переживает перезаход, перезапуск сервера,
 *       смерть и возрождение — значение копируется в {@link PlayerDataKeys}). Пока ключ есть, режим «активен».</li>
 *   <li>Режим меняется только при смене состояния (есть/нет предмета), поэтому циклического переключения нет.
 *       Если исходный режим был Creative, он сохраняется как есть, а ограничения просто снимаются.</li>
 *   <li>Если администратор вручную сменил режим на не-креатив, пока метка активна, то при потере предмета
 *       режим не трогается — только снимается метка.</li>
 * </ul>
 * Проверка раз в 10 тиков и при входе/возрождении.
 */
public class TagRiCreativeHandler {

    private static final int CHECK_INTERVAL_TICKS = 10;

    /** Находится ли игрок в ограниченном креативе по тегу (используется {@code CreativeLimitState.isLimited}). */
    public static boolean isTagLimited(Player player) {
        return player.getPersistentData().contains(PlayerDataKeys.TAG_CREATIVE_PREVIOUS_MODE);
    }

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % CHECK_INTERVAL_TICKS == 0) {
            sync(player);
        }
    }

    @SubscribeEvent
    public void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) sync(player);
    }

    private static boolean isTagged(ItemStack stack) {
        if (stack.isEmpty()) return false;
        TagRiComponent component = stack.get(TagRiComponent.TAG_RI.get());
        return component != null && component.hasTag(TagRiTags.CREATIVE);
    }

    /**
     * Есть ли у игрока предмет с тегом: 41 слот инвентаря (основные, броня, вторая рука), а также предмет «в пути» —
     * на курсоре открытого меню и в сетке крафта 2x2. Предмет в пути тоже принадлежит игроку; без этого перенос
     * предмета мышью выглядел как «потеря последнего предмета» и режим менялся прямо во время переноса.
     */
    private static boolean hasTaggedItem(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (isTagged(inventory.getItem(i))) return true;
        }
        if (isTagged(player.containerMenu.getCarried())) return true;
        if (isTagged(player.inventoryMenu.getCarried())) return true;
        for (ItemStack craftSlot : player.inventoryMenu.getCraftSlots().getItems()) {
            if (isTagged(craftSlot)) return true;
        }
        return false;
    }

    /** Сколько тиков предмета должно не быть, прежде чем вернуть исходный режим (защита от ложной «потери»). */
    private static final long RESTORE_GRACE_TICKS = 100L;

    /** С какого игрового тика предмета нет (в памяти; сбрасывается, как только предмет появился). */
    private static final java.util.Map<java.util.UUID, Long> ABSENT_SINCE = new java.util.concurrent.ConcurrentHashMap<>();

    static void sync(ServerPlayer player) {
        boolean has = hasTaggedItem(player);
        if (has) {
            ABSENT_SINCE.remove(player.getUUID());
        }
        CompoundTag data = player.getPersistentData();
        boolean active = data.contains(PlayerDataKeys.TAG_CREATIVE_PREVIOUS_MODE);

        if (has && !active) {
            GameType original = player.gameMode.getGameModeForPlayer();
            // Сначала запоминаем исходный режим и включаем метку (чтобы CreativeLimit уже считал игрока ограниченным)
            data.putInt(PlayerDataKeys.TAG_CREATIVE_PREVIOUS_MODE, original.getId());
            if (original != GameType.CREATIVE) {
                player.setGameMode(GameType.CREATIVE);
            }
        } else if (!has && active) {
            long now = player.level().getGameTime();
            long since = ABSENT_SINCE.computeIfAbsent(player.getUUID(), id -> now);
            if (now - since < RESTORE_GRACE_TICKS) {
                return; // выжидаем: предмет мог просто находиться на курсоре клиента (в творческом экране курсор известен только клиенту)
            }
            ABSENT_SINCE.remove(player.getUUID());
            GameType original = GameType.byId(data.getInt(PlayerDataKeys.TAG_CREATIVE_PREVIOUS_MODE));
            // Сначала снимаем метку, затем возвращаем режим (ограничения снимет CreativeLimitHandler на тике)
            data.remove(PlayerDataKeys.TAG_CREATIVE_PREVIOUS_MODE);
            if (original != GameType.CREATIVE && player.gameMode.getGameModeForPlayer() == GameType.CREATIVE) {
                player.setGameMode(original);
            }
        }
    }
}
