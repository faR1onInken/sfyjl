/* Copyright (c) 2026 MotionBlur. All rights reserved. */
package dev.motionblur;

import java.util.List;
import java.util.Locale;

/** Статистика прибыли (показывается только в меню). */
public final class Stats {
    private Stats() {}

    public static long profit() {
        return Config.statListed - Config.statSpent;
    }

    private static String fmt(long v) {
        return String.format(Locale.ROOT, "%,d", v).replace(',', ' ');
    }

    public static List<String> lines() {
        return List.of(
                "Куплено: " + Config.statBought + " шт. на " + fmt(Config.statSpent),
                "Выставлено: " + Config.statListedPcs + " шт. на " + fmt(Config.statListed),
                "Прибыль (ожид.): " + fmt(profit()) + " | кругов: " + Config.statRounds);
    }

    public static void reset() {
        Config.statSpent = 0;
        Config.statListed = 0;
        Config.statBought = 0;
        Config.statListedPcs = 0;
        Config.statRounds = 0;
        Config.save();
    }
}
