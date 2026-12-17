/* Copyright (c) 2026 MotionBlur. All rights reserved. */
package dev.motionblur;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Все настройки. Публичные static-поля автоматически сохраняются в config/motionblur.json. */
public final class Config {
    // ---------- продажа ----------
    public static int cycleSeconds = 120;
    public static int screenDelayMs = 300;
    public static int slotDelayMs = 150;
    public static int cmdDelayMs = 300;
    public static int clicksPerTick = 2;
    public static int maxLots = 9;
    public static String command = "ah sell {price}";
    public static boolean pricePerLot = true;
    public static boolean retryUnsold = true;
    public static boolean chatMessages = true;
    public static boolean startImmediately = true;

    // ---------- автопокупка: тайминги ----------
    public static String searchCommand = "ah search {name}";
    public static int searchIntervalSec = 10;
    public static int buyIntervalSec = 7;
    public static int menuWaitSec = 8;
    public static int menuSettleMs = 500;
    public static int confirmWaitMs = 600;
    public static int verifyDelayMs = 700;
    public static boolean shiftClick = true;
    public static boolean stopOnClose = true;
    public static int closeGraceMs = 1500;
    public static int phasePauseSec = 5;
    public static int sellBatchPauseSec = 5;
    public static int maxRounds = 0;

    // ---------- автопокупка: последний запуск ----------
    public static String buyQuery = "";
    public static long buyLimit = 0;
    public static int buyMode = 0;       // 0 = по 1 шт., 1 = по N шт., 2 = любое количество
    public static int buyN = 3;
    public static int buyStacks = 1;
    public static int buyPieces = 0;
    public static int sellPriceMode = 0; // 0 = фиксированная, 1 = наценка %
    public static long sellFixed = 0;
    public static int sellPercent = 20;
    public static long maxSpend = 0;
    public static List<String> customItems = new ArrayList<>();

    // ---------- андеркат ----------
    public static int undercutMode = 0;       // 0 = на сумму, 1 = на %
    public static long undercutAmount = 1;
    public static int undercutPercent = 1;
    public static long minSellPrice = 0;
    public static int minProfitPercent = 0;

    // ---------- автопилот (все необязательные, есть значения по умолчанию) ----------
    public static long apMaxSpend = 0;
    public static int apMarginPercent = 10;
    public static int apStacks = 1;
    public static int apMinLots = 3;
    public static int apBuyMinSec = 5;
    public static int apBuyMaxSec = 9;
    public static int apSearchMinSec = 8;
    public static int apSearchMaxSec = 14;
    public static int apPauseMinSec = 3;
    public static int apPauseMaxSec = 10;
    public static int apJitterMin = 10;
    public static int apJitterMax = 30;
    public static int apUndercutMinPct = 1;
    public static int apUndercutMaxPct = 2;
    public static int apMinProfitPercent = 3;
    public static int apRerollMinSec = 60;
    public static int apRerollMaxSec = 240;
    public static int apBuyMode = 0;              // 0 = дешевле рынка на %, 1 = по минимальной цене
    public static int apMinTolerancePercent = 0;  // режим «минимум»: допуск над минимальной ценой
    public static int apMinGapPercent = 5;        // режим «минимум»: мин. разрыв между минимумом и медианой
    public static int apNoCompMarkup = 15;        // наценка, если конкурентов нет

    // ---------- случайность задержек ----------
    public static int jitterPercent = 20;
    public static int speedPreset = 2;   // 0 = вручную, 1 = быстрый 2-5 с, 2 = средний 5-9 с, 3 = медленный 10-15 с
    public static final String[] SPEED_NAMES = {
            "Вручную (из настроек)", "Быстрый (2–5 с)", "Средний (5–9 с)", "Медленный (10–15 с)"};
    public static boolean debugMessages = true;

    // ---------- защитные остановки ----------
    public static boolean stopOnDeath = true;
    public static boolean stopOnLowHealth = false;
    public static int lowHealthPercent = 30;
    public static boolean stopOnPlayerNear = false;
    public static int playerNearRadius = 10;
    public static boolean stopOnNoMoney = true;
    public static String noMoneyText = "недостаточно, не хватает, нет денег";

    // ---------- профили и статистика ----------
    public static String profileName = "";
    public static List<String> profiles = new ArrayList<>();
    public static long statSpent = 0;
    public static long statListed = 0;
    public static int statBought = 0;
    public static int statListedPcs = 0;
    public static int statRounds = 0;

    private Config() {}

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("motionblur.json");
    }

    private static int ticks(int ms) { return (ms + 49) / 50; }

    private static int jit(int t) {
        int jp = Autopilot.active ? Autopilot.jitterPercent : jitterPercent;
        if (jp <= 0 || t <= 1) return t;
        double f = 1 + (ThreadLocalRandom.current().nextDouble() * 2 - 1) * jp / 100.0;
        return Math.max(1, (int) Math.round(t * f));
    }

    /** Режим скорости: каждая пауза выбирается случайно в диапазоне пресета. */
    private static int pre(int fallback) {
        int p = Math.max(0, Math.min(3, speedPreset));
        if (p == 0) return fallback;
        int[][] r = {{0, 0}, {2, 5}, {5, 9}, {10, 15}};
        int lo = r[p][0] * 20;
        int hi = r[p][1] * 20;
        return lo + ThreadLocalRandom.current().nextInt(hi - lo + 1);
    }

    public static String speedName() {
        return SPEED_NAMES[Math.max(0, Math.min(3, speedPreset))];
    }

    public static int cycleTicks() { return jit(Math.max(1, cycleSeconds * 20)); }
    public static int screenDelay() { return pre(jit(ticks(screenDelayMs))); }
    public static int slotDelay() { return pre(jit(ticks(slotDelayMs))); }
    public static int cmdDelay() { return pre(jit(ticks(cmdDelayMs))); }
    public static int clicksPerTick() { return Math.max(1, clicksPerTick); }
    public static int searchIntervalTicks() { return pre(jit(Math.max(1, (Autopilot.active ? Autopilot.searchIntervalSec : searchIntervalSec) * 20))); }
    public static int buyIntervalTicks() { return pre(jit(Math.max(1, (Autopilot.active ? Autopilot.buyIntervalSec : buyIntervalSec) * 20))); }
    public static int menuWaitTicks() { return Math.max(1, menuWaitSec * 20); }
    public static int menuSettleTicks() { return pre(jit(ticks(menuSettleMs))); }
    public static int confirmWaitTicks() { return Math.max(1, ticks(confirmWaitMs)); }
    public static int verifyTicks() { return Math.max(1, ticks(verifyDelayMs)); }
    public static int closeGraceTicks() { return Math.max(1, ticks(closeGraceMs)); }
    public static int phasePauseTicks() { return pre(jit(Math.max(1, (Autopilot.active ? Autopilot.phasePauseSec : phasePauseSec) * 20))); }
    public static int sellBatchPauseTicks() { return pre(jit(Math.max(1, (Autopilot.active ? Autopilot.batchPauseSec : sellBatchPauseSec) * 20))); }

    private static int c(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    public static void clamp() {
        cycleSeconds = c(cycleSeconds, 1, 86400);
        screenDelayMs = c(screenDelayMs, 0, 5000);
        slotDelayMs = c(slotDelayMs, 0, 5000);
        cmdDelayMs = c(cmdDelayMs, 0, 5000);
        clicksPerTick = c(clicksPerTick, 1, 20);
        maxLots = c(maxLots, 1, 9);
        if (command == null || command.isBlank()) command = "ah sell {price}";
        if (searchCommand == null || searchCommand.isBlank()) searchCommand = "ah search {name}";
        searchIntervalSec = c(searchIntervalSec, 1, 3600);
        buyIntervalSec = c(buyIntervalSec, 1, 600);
        menuWaitSec = c(menuWaitSec, 1, 60);
        menuSettleMs = c(menuSettleMs, 0, 5000);
        confirmWaitMs = c(confirmWaitMs, 0, 5000);
        verifyDelayMs = c(verifyDelayMs, 100, 5000);
        closeGraceMs = c(closeGraceMs, 200, 10000);
        phasePauseSec = c(phasePauseSec, 0, 3600);
        sellBatchPauseSec = c(sellBatchPauseSec, 1, 3600);
        maxRounds = c(maxRounds, 0, 1000);
        buyMode = c(buyMode, 0, 2);
        buyN = c(buyN, 1, 64);
        buyStacks = c(buyStacks, 0, 64);
        buyPieces = c(buyPieces, 0, 64);
        sellPriceMode = c(sellPriceMode, 0, 2);
        sellPercent = c(sellPercent, 0, 100);
        buyLimit = Math.max(0, buyLimit);
        sellFixed = Math.max(0, sellFixed);
        maxSpend = Math.max(0, maxSpend);
        undercutMode = c(undercutMode, 0, 1);
        undercutPercent = c(undercutPercent, 0, 90);
        undercutAmount = Math.max(0, undercutAmount);
        minSellPrice = Math.max(0, minSellPrice);
        minProfitPercent = c(minProfitPercent, 0, 1000);
        jitterPercent = c(jitterPercent, 0, 90);
        speedPreset = c(speedPreset, 0, 3);
        lowHealthPercent = c(lowHealthPercent, 1, 99);
        playerNearRadius = c(playerNearRadius, 1, 100);
        if (noMoneyText == null) noMoneyText = "";
        if (profileName == null) profileName = "";
        apMaxSpend = Math.max(0, apMaxSpend);
        apMarginPercent = c(apMarginPercent, 1, 90);
        apStacks = c(apStacks, 1, 64);
        apMinLots = c(apMinLots, 1, 45);
        apBuyMinSec = c(apBuyMinSec, 1, 600);
        apBuyMaxSec = c(apBuyMaxSec, 1, 600);
        apSearchMinSec = c(apSearchMinSec, 1, 3600);
        apSearchMaxSec = c(apSearchMaxSec, 1, 3600);
        apPauseMinSec = c(apPauseMinSec, 0, 3600);
        apPauseMaxSec = c(apPauseMaxSec, 0, 3600);
        apJitterMin = c(apJitterMin, 0, 90);
        apJitterMax = c(apJitterMax, 0, 90);
        apUndercutMinPct = c(apUndercutMinPct, 0, 50);
        apUndercutMaxPct = c(apUndercutMaxPct, 0, 50);
        apMinProfitPercent = c(apMinProfitPercent, 0, 1000);
        apRerollMinSec = c(apRerollMinSec, 10, 86400);
        apRerollMaxSec = c(apRerollMaxSec, 10, 86400);
        apBuyMode = c(apBuyMode, 0, 1);
        apMinTolerancePercent = c(apMinTolerancePercent, 0, 50);
        apMinGapPercent = c(apMinGapPercent, 0, 90);
        apNoCompMarkup = c(apNoCompMarkup, 0, 500);
        if (profiles == null) profiles = new ArrayList<>();
        if (buyQuery == null) buyQuery = "";
        if (customItems == null) customItems = new ArrayList<>();
    }

    private static boolean persistent(Field f) {
        int m = f.getModifiers();
        return Modifier.isStatic(m) && Modifier.isPublic(m) && !Modifier.isFinal(m);
    }

    public static void load() {
        try {
            Path p = path();
            if (!Files.exists(p)) {
                save();
                return;
            }
            JsonObject o = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
            for (Field f : Config.class.getDeclaredFields()) {
                if (!persistent(f)) continue;
                String n = f.getName();
                if (!o.has(n)) continue;
                Class<?> t = f.getType();
                if (t == int.class) f.setInt(null, o.get(n).getAsInt());
                else if (t == long.class) f.setLong(null, o.get(n).getAsLong());
                else if (t == boolean.class) f.setBoolean(null, o.get(n).getAsBoolean());
                else if (t == String.class) f.set(null, o.get(n).getAsString());
                else if (t == List.class) {
                    List<String> l = new ArrayList<>();
                    for (JsonElement e : o.getAsJsonArray(n)) l.add(e.getAsString());
                    f.set(null, l);
                }
            }
        } catch (Exception ignored) {
        }
        clamp();
    }

    public static void save() {
        clamp();
        try {
            JsonObject o = new JsonObject();
            for (Field f : Config.class.getDeclaredFields()) {
                if (!persistent(f)) continue;
                String n = f.getName();
                Class<?> t = f.getType();
                if (t == int.class) o.addProperty(n, f.getInt(null));
                else if (t == long.class) o.addProperty(n, f.getLong(null));
                else if (t == boolean.class) o.addProperty(n, f.getBoolean(null));
                else if (t == String.class) o.addProperty(n, (String) f.get(null));
                else if (t == List.class) {
                    JsonArray a = new JsonArray();
                    for (Object x : (List<?>) f.get(null)) a.add(String.valueOf(x));
                    o.add(n, a);
                }
            }
            Files.writeString(path(), new GsonBuilder().setPrettyPrinting().create().toJson(o));
        } catch (Exception ignored) {
        }
    }
}
