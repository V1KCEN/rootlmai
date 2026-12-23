package com.example.examplemod.rootimpact.compat.avatar;

/**
 * Флаги защиты прогрессии. Миксины Avatar блокируют обычное удаление прогрессии ({@code resetProgress},
 * очистка карты прогрессии в {@code clearElements}); полный сброс разрешён только административной командой ROOT IMPACT,
 * которая на время операции включает {@link #allowWipe()}.
 */
public final class AvatarGuards {

    private static final ThreadLocal<Boolean> WIPE_ALLOWED = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static final ThreadLocal<Boolean> GNOSIS_GRANT = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private AvatarGuards() {
    }

    public static boolean wipeAllowed() {
        return WIPE_ALLOWED.get();
    }

    /** Выполняет действие, разрешая полный сброс прогрессии (только для команды администратора). */
    public static void runWithWipeAllowed(Runnable action) {
        WIPE_ALLOWED.set(Boolean.TRUE);
        try {
            action.run();
        } finally {
            WIPE_ALLOWED.set(Boolean.FALSE);
        }
    }

    /** Идёт ли сейчас выдача элемента от Гнозиса (не считать её «внешним» источником). */
    public static boolean gnosisGrantInProgress() {
        return GNOSIS_GRANT.get();
    }

    public static void runAsGnosisGrant(Runnable action) {
        GNOSIS_GRANT.set(Boolean.TRUE);
        try {
            action.run();
        } finally {
            GNOSIS_GRANT.set(Boolean.FALSE);
        }
    }
}
