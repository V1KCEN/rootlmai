package com.example.examplemod.rootimpact.compat.avatar;

/**
 * Результаты проверки итогового байткода хуков Carry Aloft. Пишет {@link AvatarMixinPlugin} во время трансформации классов
 * Avatar (после применения миксинов), читает {@link AvatarCarryAloftSync#audit()}.
 * <p>
 * ВАЖНО: класс намеренно содержит только типы JDK. Он загружается раньше игровых классов, а загрузка класса, у которого ещё
 * есть неприменённые миксины, из плагина миксинов приводит к ошибке реентерабельности. Не добавлять сюда типы Minecraft,
 * Avatar или {@code ExampleMod}.
 * <p>
 * Состояние по умолчанию — «не подтверждено» (null): если миксин не применился или был отброшен Mixin'ом при ошибке,
 * {@code postApply} для него не вызывается, и функция останется выключенной.
 */
final class AvatarCarryAloftVerification {

    /** Итог проверки одного места внедрения. */
    record Result(boolean verified, String detail) {
    }

    private static volatile Result tick;
    private static volatile Result drop;

    private AvatarCarryAloftVerification() {
    }

    static void recordTick(boolean verified, String detail) {
        tick = new Result(verified, detail);
    }

    static void recordDrop(boolean verified, String detail) {
        drop = new Result(verified, detail);
    }

    /** Место 1: {@code CarryAloft$Action.tick()}, сразу после {@code held = false}. null — проверка не выполнялась. */
    static Result tick() {
        return tick;
    }

    /** Место 2: {@code CarryAloft.drop(...)}, начало метода. null — проверка не выполнялась. */
    static Result drop() {
        return drop;
    }
}
