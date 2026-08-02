package com.qweasd.seasongreenhouse.greenhouse;

import com.qweasd.seasongreenhouse.config.Config;
public final class GreenhouseGrowthController {
    private static final ThreadLocal<Boolean> BONUS_TICK = ThreadLocal.withInitial(() -> false);

    private GreenhouseGrowthController() {
    }

    public static int effectiveGrowthPercent(GreenhouseEnvironment environment) {
        return Math.max(0, environment.lightPercent() * Config.fullLightGrowthPercent() / 100);
    }

    public static boolean isBonusTick() {
        return BONUS_TICK.get();
    }

    public static void runBonusTicks(Runnable action) {
        BONUS_TICK.set(true);
        try {
            action.run();
        } finally {
            BONUS_TICK.remove();
        }
    }
}
