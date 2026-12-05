package com.example.examplemod.forge;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.Set;

/**
 * Валидатор условий кузницы.
 * <p>
 * Проверяет, выполнены ли требования для крафта предмета, требующего
 * определённый уровень кузницы.
 * <p>
 * Использует {@link ForgeSearch} для сканирования блоков в радиусе.
 * Не выполняет сканирование по тикам — только по запросу.
 */
public class ForgeValidator {

    /** Предметы, которые всегда можно скрафтить (исключения) */
    private static final Set<Item> ALWAYS_CRAFTABLE = Set.of(
            Items.BUCKET, Items.SHEARS, Items.ANVIL, Items.CHIPPED_ANVIL, Items.DAMAGED_ANVIL
    );

    /** Результат проверки условий кузницы. Порядок констант = приоритет сообщений. */
    public enum Result {
        /** Крафт разрешён. */
        OK(null),
        /** Кузница не обустроена. */
        NO_FORGE("Необходимо обустроить кузницу"),
        /** Незеритовая вещь создаётся не в Незере. */
        NOT_NETHER("Недостаточно тепла! Попробуйте выбрать место погорячее."),
        /** В Незере, но горячих элементов (лавы) недостаточно. */
        NOT_HOT("Недостаточно тепла! Добавьте горячих элементов.");

        private final String message;

        Result(String message) {
            this.message = message;
        }

        /** Текст для ActionBar или null, если крафт разрешён. */
        public String message() {
            return message;
        }
    }

    /**
     * Проверяет, можно ли скрафтить данный предмет в данной позиции.
     *
     * @param level  уровень
     * @param pos    позиция верстака (или кузнечного стола для Tier III)
     * @param item   предмет, который пытаемся скрафтить
     * @return true если крафт разрешён
     */
    public static boolean canCraft(Level level, BlockPos pos, Item item) {
        return check(level, pos, item) == Result.OK;
    }

    /**
     * Последовательная проверка с приоритетом сообщений (возвращается ровно один результат):
     * 1) обустроена ли кузница; 2) для незерита — находится ли игрок в Незере; 3) для незерита — достаточно ли горячих элементов.
     */
    public static Result check(Level level, BlockPos pos, Item item) {
        // Исключения — всегда можно
        if (ALWAYS_CRAFTABLE.contains(item)) return Result.OK;

        ForgeTier requiredTier = ForgeTier.getRequiredTier(item);
        if (requiredTier == null) return Result.OK; // предмет не требует кузницы

        return switch (requiredTier) {
            case TIER_1 -> validateTier1(level, pos) ? Result.OK : Result.NO_FORGE;
            case TIER_2 -> validateTier2(level, pos) ? Result.OK : Result.NO_FORGE;
            case TIER_3 -> checkTier3(level, pos);
        };
    }

    /**
     * Tier I: радиус 3 блока от верстака.
     * Требуется: наковальня + горящая печь/плавильня + лава (любая).
     */
    private static boolean validateTier1(Level level, BlockPos pos) {
        int r = ForgeTier.TIER_1.getRadiusXZ();
        int ry = ForgeTier.TIER_1.getRadiusY();

        boolean hasAnvil = ForgeSearch.findBlock(level, pos, r, ry, ForgeSearch.IS_ANVIL);
        boolean hasLitFurnace = ForgeSearch.findBlock(level, pos, r, ry, ForgeSearch.IS_LIT_FURNACE);
        boolean hasLava = ForgeSearch.findBlock(level, pos, r, ry, ForgeSearch.IS_LAVA);

        return hasAnvil && hasLitFurnace && hasLava;
    }

    /**
     * Tier II: радиус 2 блока от верстака.
     * Требуется: наковальня + горящая плавильня + текучая вода + текучая лава.
     * Источники воды/лавы НЕ подходят.
     */
    private static boolean validateTier2(Level level, BlockPos pos) {
        int r = ForgeTier.TIER_2.getRadiusXZ();
        int ry = ForgeTier.TIER_2.getRadiusY();

        boolean hasAnvil = ForgeSearch.findBlock(level, pos, r, ry, ForgeSearch.IS_ANVIL);
        boolean hasLitBlastFurnace = ForgeSearch.findBlock(level, pos, r, ry, ForgeSearch.IS_LIT_BLAST_FURNACE);
        boolean hasFlowingWater = ForgeSearch.findBlock(level, pos, r, ry, ForgeSearch.IS_FLOWING_WATER);
        boolean hasFlowingLava = ForgeSearch.findBlock(level, pos, r, ry, ForgeSearch.IS_FLOWING_LAVA);

        return hasAnvil && hasLitBlastFurnace && hasFlowingWater && hasFlowingLava;
    }

    /**
     * Tier III: радиус 2 блока по XZ, 1 блок по Y от кузнечного стола.
     * Требуется: наковальня (обустроенная кузница), измерение Незер и минимум 8 источников лавы.
     */
    private static Result checkTier3(Level level, BlockPos pos) {
        int r = ForgeTier.TIER_3.getRadiusXZ();
        int ry = ForgeTier.TIER_3.getRadiusY();

        // 1) Кузница обустроена?
        if (!ForgeSearch.findBlock(level, pos, r, ry, ForgeSearch.IS_ANVIL)) {
            return Result.NO_FORGE;
        }
        // 2) Нужное измерение?
        if (!level.dimension().location().equals(net.minecraft.resources.ResourceLocation.parse("minecraft:the_nether"))) {
            return Result.NOT_NETHER;
        }
        // 3) Достаточно горячих элементов?
        if (ForgeSearch.countBlocks(level, pos, r, ry, ForgeSearch.IS_LAVA_SOURCE) < 8) {
            return Result.NOT_HOT;
        }
        return Result.OK;
    }
}
