package com.example.examplemod.rootimpact.repair;

import net.minecraft.core.component.DataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

/**
 * Обработчик системы починки (раздел 4 ROOT_IMPACT_SPEC.md).
 * <p>
 * Реализует:
 * <ul>
 *   <li>Ограничение ремонтов через {@code repair_count} (Data Component)</li>
 *   <li>Запрет объединения двух одинаковых предметов в наковальне</li>
 *   <li>Разрешение починки материалом, переименования, переноса зачарований</li>
 *   <li>Усиленная починка материалом (железо ×1.5, алмаз ×1.25, незерит ×1.25)</li>
 *   <li>Увеличение {@code repair_count} на 1 за каждый успешный ремонт материалом</li>
 *   <li>Сообщение "Материал истощен, починка невозможна!" при достижении лимита</li>
 *   <li>Тултип "Осталось ремонтов: X"</li>
 * </ul>
 * <p>
 * Использует {@link AnvilUpdateEvent} для проверки/блокировки результата и применения
 * усиленной починки, и {@link ItemTooltipEvent} для отображения оставшихся ремонтов.
 * Работает только при взаимодействии с наковальней — без тиков и сканирования.
 */
public class RepairHandler {

    /** Сообщение при достижении лимита ремонтов */
    private static final Component REPAIR_LIMIT_MESSAGE =
            Component.literal("Материал истощен, починка невозможна!");

    /** Префикс тултипа оставшихся ремонтов */
    private static final String REMAINING_REPAIRS_PREFIX = "Осталось ремонтов: ";

    /**
     * Обрабатывает обновление наковальни.
     * <p>
     * Вызывается при каждом изменении слотов наковальни.
     * Проверяет:
     * <ul>
     *   <li>Если это объединение двух одинаковых предметов — блокирует результат</li>
     *   <li>Если это починка материалом и лимит достигнут — блокирует результат + сообщение</li>
     *   <li>Если это починка материалом — применяет усиленную починку</li>
     *   <li>Если это переименование или перенос зачарований — разрешает (vanilla)</li>
     * </ul>
     */
    @SubscribeEvent
    public void onAnvilUpdate(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();

        // Пустой левый слот — нечего обрабатывать
        if (left.isEmpty()) return;

        // === Запрет объединения двух одинаковых предметов ===
        // Блокируем ТОЛЬКО чистый ремонт прочности: два одинаковых повреждаемых
        // предмета без операции зачарований. Если объединение выполняется ради
        // зачарований (правая часть вносит чары) — даём vanilla сформировать результат,
        // а последующая пост-обработка (AnvilMenuEnchantMixin) применяет капы ROOT IMPACT.
        if (!right.isEmpty() && isSameItemCombination(left, right)
                && !isEnchantOperation(right)) {
            event.setOutput(ItemStack.EMPTY);
            event.setCanceled(true);
            return;
        }

        // === Починка материалом ===
        if (!right.isEmpty() && isRepairMaterial(left, right)) {
            int repairCount = getRepairCount(left);
            int limit = RepairLimits.getRepairLimit(left.getItem());

            // Если предмет не ремонтопригоден — не вмешиваемся
            if (limit < 0) return;

            // Целый предмет чинить нечего: ванильное поведение (пустой результат), repair_count не трогаем
            if (left.getDamageValue() <= 0) return;

            // Если лимит достигнут — блокируем результат и сообщаем
            if (repairCount >= limit) {
                event.setOutput(ItemStack.EMPTY);
                event.setCanceled(true);
                if (event.getPlayer() != null) {
                    event.getPlayer().displayClientMessage(REPAIR_LIMIT_MESSAGE, true);
                }
                return;
            }

            // Применяем усиленную починку материалом
            applyEnhancedRepair(event, left, right);
        }
        // Переименование и перенос зачарований — vanilla, не вмешиваемся
    }

    /**
     * Применяет усиленную починку материалом.
     * <p>
     * Копирует левый предмет, вычисляет усиленное восстановление прочности
     * (vanilla восстановление × множитель материала) и устанавливает результат.
     * <p>
     * {@code repair_count} увеличивается на 1 прямо в выходном стаке. Это гарантирует,
     * что и обычный клик (результат берётся из resultSlots), и SHIFT-click
     * (копия resultSlots через moveItemStackTo) получают одинаковый инкремент — ровно 1.
     * При переименовании/переносе зачарований (не ремонт материалом) метод не вызывается,
     * поэтому {@code repair_count} там не изменяется.
     */
    private static void applyEnhancedRepair(AnvilUpdateEvent event, ItemStack left, ItemStack right) {
        int maxDamage = left.getMaxDamage();
        int currentDamage = left.getDamageValue();

        // Вся логика расхода: берём материалы по одному, пока предмет не починен или материалы не кончились.
        // Восстановление за один материал: (maxDamage / 4) x множитель материала (мин. 1).
        float multiplier = RepairLimits.getRepairMaterialMultiplier(right.getItem());
        int perMaterial = Math.max(1, (int) ((maxDamage / 4) * multiplier));

        int remainingDamage = currentDamage;
        int used = 0;
        int available = right.getCount();
        while (remainingDamage > 0 && used < available) {
            remainingDamage -= perMaterial;
            used++;
        }

        ItemStack output = left.copy();
        output.setDamageValue(Math.max(0, remainingDamage));

        // repair_count увеличивается ровно на 1 за операцию, сколько бы материалов ни было потрачено
        // (намеренно сохранённое поведение). Значение запекается в выходной стак, чтобы и обычный клик, и
        // SHIFT-click получили одинаковый инкремент.
        int repairCount = getRepairCount(left);
        setRepairCount(output, repairCount + 1);

        event.setOutput(output);
        // Расходуем только реально нужные материалы; излишек остаётся во втором слоте наковальни
        event.setMaterialCost(used);
        // Стоимость: базовая 1 + repair_count (как раньше)
        event.setCost(1L + repairCount);
    }

    /** Материалы, которыми ваниль чинит предметы на наковальне (для определения «ремонтируется ли материалом»). */
    private static final net.minecraft.world.item.Item[] MATERIAL_CANDIDATES = {
            Items.OAK_PLANKS, Items.COBBLESTONE, Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND,
            Items.NETHERITE_INGOT, Items.LEATHER, Items.TURTLE_SCUTE, Items.PHANTOM_MEMBRANE,
            Items.BREEZE_ROD, Items.ARMADILLO_SCUTE
    };

    /** Предел «Слишком дорого!» в ванили: операция с итоговой стоимостью >= 40 недоступна. */
    private static final int VANILLA_TOO_EXPENSIVE = 40;

    /** Есть ли у предмета материал для починки на наковальне (определяется самим предметом, без своих списков). */
    private static boolean hasRepairMaterial(ItemStack stack) {
        for (net.minecraft.world.item.Item candidate : MATERIAL_CANDIDATES) {
            if (stack.getItem().isValidRepairItem(stack, new ItemStack(candidate))) return true;
        }
        return false;
    }

    /**
     * Сколько ещё починок материалом позволит ванильное правило «Слишком дорого!» (для предметов без лимита мода).
     * Стоимость операции = накопленный штраф + число материалов; штраф после каждой операции: 2n+1.
     * Число материалов берётся для полной починки при текущем износе (минимум 1).
     */
    private static int vanillaRemaining(ItemStack stack) {
        int penalty = stack.getOrDefault(DataComponents.REPAIR_COST, 0);
        int perMaterial = Math.max(1, stack.getMaxDamage() / 4);
        int needed = Math.max(1, (int) Math.ceil(stack.getDamageValue() / (double) perMaterial));

        int remaining = 0;
        long cost = penalty;
        while (remaining < 99 && cost + needed < VANILLA_TOO_EXPENSIVE) {
            remaining++;
            cost = cost * 2 + 1;
        }
        return remaining;
    }

    /**
     * Добавляет в подсказку количество оставшихся починок у всех предметов, которые чинятся материалом.
     * <ul>
     *   <li>Предметы с лимитом мода (железо/алмаз/незерит): «Осталось ремонтов: X из N» (X = лимит − repair_count).</li>
     *   <li>Остальные ремонтируемые предметы (дерево, камень, золото, кожа, кольчуга, элитры, щит и т.д.):
     *       число починок до ванильного «Слишком дорого!» по накопленному штрафу предмета.</li>
     *   <li>Лук, арбалет, трезубец: починки материалом не существует — так и написано, ложного лимита нет.</li>
     *   <li>Предметы без прочности/ремонта (еда, блоки и т.п.): строка не показывается.</li>
     * </ul>
     */
    @SubscribeEvent
    public void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !stack.isDamageableItem()) return;

        int limit = RepairLimits.getRepairLimit(stack.getItem());
        List<Component> tooltip = event.getToolTip();

        if (!hasRepairMaterial(stack)) {
            if (limit >= 0) {
                tooltip.add(Component.literal("Починка материалом недоступна").withStyle(ChatFormatting.GRAY));
            }
            return;
        }

        int remaining;
        String text;
        if (limit >= 0) {
            remaining = Math.max(0, limit - getRepairCount(stack));
            text = REMAINING_REPAIRS_PREFIX + remaining + " из " + limit;
        } else {
            remaining = vanillaRemaining(stack);
            text = REMAINING_REPAIRS_PREFIX + remaining;
        }
        tooltip.add(Component.literal(text).withStyle(remaining == 0 ? ChatFormatting.RED : ChatFormatting.GRAY));
    }

    /**
     * Проверяет, является ли комбинация объединением двух одинаковых предметов.
     * <p>
     * Два одинаковых предмета (например, два меча) — это ремонт объединением,
     * который запрещён. Материал (слиток) и книга — не одинаковые предметы.
     */
    private static boolean isSameItemCombination(ItemStack left, ItemStack right) {
        // Оба предмета должны быть одинаковыми
        if (left.getItem() != right.getItem()) return false;

        // Оба должны быть ремонтопригодными (иметь прочность)
        if (!left.isDamageableItem() || !right.isDamageableItem()) return false;

        // Книга зачарований — не предмет для объединения
        if (right.is(net.minecraft.tags.ItemTags.LECTERN_BOOKS)) return false;

        return true;
    }

    /**
     * Определяет, является ли объединение двух одинаковых предметов операцией зачарований,
     * а не чистым ремонтом прочности.
     * <p>
     * Операция считается операцией зачарований, если правая часть вносит какие-либо
     * зачарования в результат: это либо зачарованная книга (STORED_ENCHANTMENTS),
     * либо зачарованный инструмент/оружие/броня (компонент ENCHANTMENTS).
     * <p>
     * Если правая часть не содержит зачарований — это чистый ремонт прочности,
     * который запрещён ROOT IMPACT Repair System.
     */
    private static boolean isEnchantOperation(ItemStack right) {
        // Зачарованная книга — всегда операция зачарований.
        if (right.has(DataComponents.STORED_ENCHANTMENTS)) return true;
        // Зачарованный предмет (инструмент/оружие/броня).
        return !EnchantmentHelper.getEnchantmentsForCrafting(right).isEmpty();
    }

    /**
     * Проверяет, является ли правый слот материалом для починки левого.
     * <p>
     * Использует vanilla {@code Item.isValidRepairItem()}.
     */
    private static boolean isRepairMaterial(ItemStack left, ItemStack right) {
        return left.getItem().isValidRepairItem(left, right);
    }

    /**
     * Возвращает текущий {@code repair_count} предмета.
     */
    private static int getRepairCount(ItemStack stack) {
        return stack.getOrDefault(RepairCountComponent.REPAIR_COUNT.get(), 0);
    }

    /**
     * Устанавливает {@code repair_count} предмета.
     */
    private static void setRepairCount(ItemStack stack, int count) {
        stack.set(RepairCountComponent.REPAIR_COUNT.get(), count);
    }
}