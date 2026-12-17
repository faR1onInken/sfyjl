/* Copyright (c) 2026 MotionBlur. All rights reserved. */
package dev.motionblur;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/** Автопилот: сам выбирает тайминги в заданных диапазонах и периодически меняет их. */
public final class Autopilot {
    public static boolean active;
    public static int buyIntervalSec = 7;
    public static int searchIntervalSec = 10;
    public static int phasePauseSec = 5;
    public static int batchPauseSec = 5;
    public static int jitterPercent = 20;
    public static double undercutPct = 1;
    private static long nextReroll;

    private Autopilot() {}

    private static int rnd(int a, int b) {
        int lo = Math.min(a, b);
        int hi = Math.max(a, b);
        return lo + ThreadLocalRandom.current().nextInt(hi - lo + 1);
    }

    public static void start(long now) {
        active = true;
        reroll(now);
    }

    public static void stop() {
        active = false;
    }

    public static void tick(long now) {
        if (active && now >= nextReroll) reroll(now);
    }

    private static void reroll(long now) {
        buyIntervalSec = Math.max(1, rnd(Config.apBuyMinSec, Config.apBuyMaxSec));
        searchIntervalSec = Math.max(1, rnd(Config.apSearchMinSec, Config.apSearchMaxSec));
        phasePauseSec = rnd(Config.apPauseMinSec, Config.apPauseMaxSec);
        batchPauseSec = Math.max(1, rnd(Config.apPauseMinSec, Config.apPauseMaxSec));
        jitterPercent = rnd(Config.apJitterMin, Config.apJitterMax);
        int lo = Math.min(Config.apUndercutMinPct, Config.apUndercutMaxPct);
        int hi = Math.max(Config.apUndercutMinPct, Config.apUndercutMaxPct);
        undercutPct = lo + ThreadLocalRandom.current().nextDouble() * (hi - lo);
        nextReroll = now + 20L * rnd(Config.apRerollMinSec, Config.apRerollMaxSec);
    }

    public static String status() {
        if (Config.speedPreset > 0) {
            return "режим скорости: " + Config.speedName() + ", андеркат "
                    + String.format(Locale.ROOT, "%.1f", undercutPct) + "%";
        }
        return "покупка раз в " + buyIntervalSec + " с, поиск раз в " + searchIntervalSec
                + " с, андеркат " + String.format(Locale.ROOT, "%.1f", undercutPct) + "%";
    }
}
