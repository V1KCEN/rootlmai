package com.example.examplemod.rootimpact.tagri;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.ChatFormatting;

import java.util.Set;

/**
 * Константы тегов системы тегов предметов ROOT IMPACT ({@code /tagri})
 * и соответствующие им строки отображения в lore.
 * <p>
 * Теги хранятся в Data Component предмета. Dieser класс содержит только
 * константы и вспомогательные методы — никакой логики.
 */
public final class TagRiTags {

    private TagRiTags() {
    }

    /** Тег: предмет выпадает из инвентаря при смерти владельца */
    public static final String DEATHDROP = "deathdrop";

    /** Предмет выпадает при переходе владельца в состояние призрака. */
    public static final String GHOSTDROP = "ghostdrop";

    /** Тег: пока предмет в инвентаре, владелец находится в ограниченном креативе */
    public static final String CREATIVE = "creative";

    /**
     * Теги {@code deathwear5/3/1}: работают как {@code gentle5/3/1} (запас срабатываний, который тратится при уроне
     * владельцу) и дополнительно отнимают 1 единицу прочности предмета при смерти владельца.
     */
    public static final String DEATHWEAR_5 = "deathwear5";
    public static final String DEATHWEAR_3 = "deathwear3";
    public static final String DEATHWEAR_1 = "deathwear1";

    /** Старое название тега ({@code deathwear}): при чтении данных автоматически превращается в {@code deathwear5}. */
    public static final String LEGACY_DEATHWEAR = "deathwear";

    public static final Set<String> DEATHWEAR_TAGS = Set.of(DEATHWEAR_5, DEATHWEAR_3, DEATHWEAR_1);

    /** Теги прочности gentle (взаимно исключающие) */
    public static final String GENTLE_5 = "gentle5";
    public static final String GENTLE_3 = "gentle3";
    public static final String GENTLE_1 = "gentle1";

    /** Неизменяемый набор всех gentle-тегов */
    public static final Set<String> GENTLE_TAGS = Set.of(GENTLE_5, GENTLE_3, GENTLE_1, DEATHWEAR_5, DEATHWEAR_3, DEATHWEAR_1);

    /**
     * Возвращает начальное значение ресурса gentle для указанного тега.
     *
     * @param tag название тега gentle
     * @return количество срабатываний (5, 3 или 1), или 0 для неизвестного тега
     */
    public static int gentleUses(String tag) {
        return switch (tag) {
            case GENTLE_5, DEATHWEAR_5 -> 5;
            case GENTLE_3, DEATHWEAR_3 -> 3;
            case GENTLE_1, DEATHWEAR_1 -> 1;
            default -> 0;
        };
    }

    /** Единый стиль описаний тегов — как у подписи «Взято извне»: сиреневый ромб + курсив цвета морской волны. */
    private static Component lore(String text) {
        return Component.literal("\u25C6 ").withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(text).withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
    }

    /** Описание тега {@link #DEATHDROP} */
    public static final Component LORE_DEATHDROP = lore("Не уйдёт с владельцем");

    /** «Погребальный залог»: предмет останется в мире, когда владелец станет призраком. */
    public static final Component LORE_GHOSTDROP = Component.literal("\u2726 ").withStyle(ChatFormatting.DARK_PURPLE)
            .append(Component.literal("Погребальный залог").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD))
            .append(Component.literal(" — останется в мире, когда владелец станет призраком")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));

    /** Описание тега {@link #CREATIVE} */
    public static final Component LORE_CREATIVE = lore("Дарует ограниченный креатив");

    /** Описания тегов {@code gentle5/3/1} */
    public static final Component LORE_GENTLE_5 = lore("Хрупкий предмет");
    public static final Component LORE_GENTLE_3 = lore("Очень хрупкий предмет");
    public static final Component LORE_GENTLE_1 = lore("Подобен нежному цветку");

    /** Собственные описания тегов {@code deathwear5/3/1} (не копируют gentle): хрупкость + износ при смерти. */
    public static final Component LORE_DEATHWEAR_5 = lore("Рок: переживёт 5 ударов, смерть владельца крадёт прочность");
    public static final Component LORE_DEATHWEAR_3 = lore("Рок: переживёт 3 удара, смерть владельца крадёт прочность");
    public static final Component LORE_DEATHWEAR_1 = lore("Рок: переживёт 1 удар, смерть владельца крадёт прочность");

    /**
     * Получить компонент lore по названию тега.
     *
     * @param tag название тега
     * @return компонент lore, или пустой компонент для неизвестного тега
     */
    public static Component loreForTag(String tag) {
        return switch (tag) {
            case DEATHDROP -> LORE_DEATHDROP;
            case GHOSTDROP -> LORE_GHOSTDROP;
            case CREATIVE -> LORE_CREATIVE;
            case DEATHWEAR_5 -> LORE_DEATHWEAR_5;
            case DEATHWEAR_3 -> LORE_DEATHWEAR_3;
            case DEATHWEAR_1 -> LORE_DEATHWEAR_1;
            case GENTLE_5 -> LORE_GENTLE_5;
            case GENTLE_3 -> LORE_GENTLE_3;
            case GENTLE_1 -> LORE_GENTLE_1;
            default -> Component.literal(tag);
        };
    }
}
