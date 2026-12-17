/* Copyright (c) 2026 MotionBlur. All rights reserved. */
package dev.motionblur;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Автопокупка: /ah search -> покупка лотов не дороже лимита -> продажа купленного -> по кругу. */
public final class AutoBuyer {
    private enum Phase { SEARCH, WAIT_MENU, SCAN, AFTER_CLICK, VERIFY, WAIT_BUY, WAIT_NEXT, PRICE_PAUSE, PRICE_SEARCH, PRICE_WAIT, SELLING, PAUSE }

    private record Lot(int slot, int count, long price, String key) {}

    public static boolean running;

    private static Phase phase = Phase.PAUSE;
    private static int timer, waited, closedTicks, before, stackSize, rounds, purchased, pendingCount;
    private static int stacks, pieces, mode, n;
    private static boolean menuSeen, confirmClicked, stackDetected, budgetBlocked;
    private static String query = "", needle = "";
    private static long limit, spent, pendingPrice, maxSpend;
    private static long tickCount, lastBuyTick, roundSpent;
    private static boolean auto;
    private static String me = "";
    private static int settleNeed;
    private static boolean directSell;
    private static int dbgNonEmpty, dbgMatch, dbgStale, dbgNoPrice, dbgBig, dbgUsed, dbgPrice;
    private static String dbgSample = "", dbgEx = "", dbgLore = "", dbgNote = "";
    private static long dbgLast;
    private static final Set<String> used = new HashSet<>();

    private AutoBuyer() {}

    // ---------------- запуск / остановка ----------------

    public static void start() {
        if (MotionBlurSeller.running) {
            MotionBlurSeller.say("Сначала остановите продажу.");
            return;
        }
        query = Config.buyQuery.trim();
        needle = norm(query);
        limit = Config.buyLimit;
        mode = Config.buyMode;
        n = Math.max(1, Config.buyN);
        maxSpend = Config.maxSpend;
        stacks = Config.buyStacks;
        pieces = Config.buyPieces;
        stackSize = 64;
        stackDetected = false;
        purchased = 0;
        spent = 0;
        rounds = 0;
        used.clear();
        auto = false;
        Autopilot.stop();
        if (isDone()) {
            MotionBlurSeller.say("Цель покупки слишком мала (для режима «по N» цель должна быть не меньше N).");
            return;
        }
        running = true;
        phase = Phase.SEARCH;
        timer = 0;
        waited = 0;
        MotionBlurSeller.msg("Автопокупка запущена: " + query + ", лимит за 1 шт.: " + limit);
    }

    /** Автопилот: нужен только предмет. Лимит покупки и цена продажи считаются по рынку. */
    public static void startAuto() {
        if (MotionBlurSeller.running) {
            MotionBlurSeller.say("Сначала остановите продажу.");
            return;
        }
        query = Config.buyQuery.trim();
        needle = norm(query);
        if (needle.isEmpty()) {
            MotionBlurSeller.say("Выберите предмет.");
            return;
        }
        limit = 0;
        mode = 2;
        n = 1;
        maxSpend = Config.apMaxSpend;
        stacks = Config.apStacks;
        pieces = 0;
        stackSize = 64;
        stackDetected = false;
        purchased = 0;
        spent = 0;
        roundSpent = 0;
        rounds = 0;
        used.clear();
        MinecraftClient mc = MinecraftClient.getInstance();
        me = mc.player == null ? "" : norm(mc.player.getName().getString());
        auto = true;
        Autopilot.start(tickCount);
        running = true;
        phase = Phase.SEARCH;
        timer = 0;
        waited = 0;
        MotionBlurSeller.msg("Автопилот запущен: " + query);
    }

    public static void stop(String reason) {
        boolean was = running;
        running = false;
        auto = false;
        Autopilot.stop();
        phase = Phase.PAUSE;
        if (MotionBlurSeller.running) MotionBlurSeller.stop(reason);
        else if (was) MotionBlurSeller.msg(reason);
    }

    // ---------------- тик ----------------

    public static void tick(MinecraftClient mc) {
        tickCount++;
        if (running && auto) Autopilot.tick(tickCount);
        if (!running) return;
        try {
            step(mc);
        } catch (Exception e) {
            stop("Ошибка: " + e);
        }
    }

    private static void step(MinecraftClient mc) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            stop("Остановлено: вы вышли из мира.");
            return;
        }
        switch (phase) {
            case SEARCH -> {
                String cmd = Config.searchCommand.replace("{name}", query);
                if (cmd.startsWith("/")) cmd = cmd.substring(1);
                mc.player.networkHandler.sendChatCommand(cmd);
                menuSeen = false;
                closedTicks = 0;
                waited = 0;
                settleNeed = Config.menuSettleTicks();
                phase = Phase.WAIT_MENU;
            }
            case WAIT_MENU -> {
                waited++;
                HandledScreen<?> hs = container(mc);
                if (hs != null && !isConfirm(hs) && top(hs) >= 45 && waited >= settleNeed) {
                    menuSeen = true;
                    closedTicks = 0;
                    phase = Phase.SCAN;
                } else if (waited > Config.menuWaitTicks()) {
                    menuSeen = false;
                    phase = Phase.WAIT_NEXT;
                    timer = Config.searchIntervalTicks();
                    if (Config.debugMessages) {
                        MotionBlurSeller.say("Отладка: аукцион не открылся за " + Config.menuWaitSec + " с после команды поиска"
                                + (hs != null ? " (открыт экран с " + top(hs) + " слотами, нужно 45+)" : "")
                                + ". Проверьте команду поиска в настройках.");
                    }
                }
            }
            case SCAN -> {
                HandledScreen<?> hs = container(mc);
                if (hs == null) {
                    userClosedCheck(mc);
                    return;
                }
                closedTicks = 0;
                if (isConfirm(hs)) {
                    clickConfirm(mc, hs);
                    return;
                }
                detectStack(hs);
                if (auto) limit = autoLimit(hs, me);
                if (isDone()) {
                    finishBuy(mc);
                    return;
                }
                Lot best = findBest(hs);
                if (best == null) {
                    debugReport();
                    if (budgetBlocked) {
                        stop("Достигнут лимит трат. Остановлено.");
                        return;
                    }
                    phase = Phase.WAIT_NEXT;
                    timer = Config.searchIntervalTicks();
                    return;
                }
                before = countMatching(mc.player.getInventory());
                pendingPrice = best.price();
                pendingCount = best.count();
                used.add(best.key());
                lastBuyTick = tickCount;
                if (used.size() > 500) used.clear();
                mc.interactionManager.clickSlot(hs.getScreenHandler().syncId, best.slot(), 0,
                        Config.shiftClick ? SlotActionType.QUICK_MOVE : SlotActionType.PICKUP, mc.player);
                confirmClicked = false;
                waited = 0;
                phase = Phase.AFTER_CLICK;
            }
            case AFTER_CLICK -> {
                waited++;
                HandledScreen<?> hs = container(mc);
                if (hs != null && isConfirm(hs) && !confirmClicked) {
                    clickConfirm(mc, hs);
                    confirmClicked = true;
                    waited = 0;
                    phase = Phase.VERIFY;
                    return;
                }
                if (waited >= Config.confirmWaitTicks()) {
                    waited = 0;
                    phase = Phase.VERIFY;
                }
            }
            case VERIFY -> {
                waited++;
                HandledScreen<?> hs = container(mc);
                if (hs != null && isConfirm(hs) && !confirmClicked) {
                    clickConfirm(mc, hs);
                    confirmClicked = true;
                    waited = 0;
                    return;
                }
                if (waited < Config.verifyTicks()) return;
                int delta = countMatching(mc.player.getInventory()) - before;
                if (delta > 0) {
                    purchased += delta;
                    long paid = (delta == pendingCount) ? pendingPrice : pendingPrice * delta / Math.max(1, pendingCount);
                    spent += paid;
                    roundSpent += paid;
                    Config.statSpent += paid;
                    Config.statBought += delta;
                    Config.save();
                    MotionBlurSeller.msg("Куплено +" + delta + " (всего " + purchased + "), потрачено: " + spent);
                } else if (Config.debugMessages) {
                    MotionBlurSeller.say("Отладка: клик по лоту был, но предмет не появился в инвентаре (окно подтверждения: "
                            + (confirmClicked ? "нажато" : "не было") + ").");
                }
                if (isDone()) {
                    finishBuy(mc);
                    return;
                }
                phase = Phase.WAIT_BUY;
                timer = Config.buyIntervalTicks();
            }
            case WAIT_BUY -> {
                if (userClosedCheck(mc)) return;
                if (--timer <= 0) phase = Phase.SCAN;
            }
            case WAIT_NEXT -> {
                if (userClosedCheck(mc)) return;
                if (--timer <= 0) phase = Phase.SEARCH;
            }
            case PRICE_PAUSE -> {
                if (--timer <= 0) {
                    if (directSell) startSelling(mc, Screens.sellUnit());
                    else phase = Phase.PRICE_SEARCH;
                }
            }
            case PRICE_SEARCH -> {
                String cmd = Config.searchCommand.replace("{name}", query);
                if (cmd.startsWith("/")) cmd = cmd.substring(1);
                mc.player.networkHandler.sendChatCommand(cmd);
                waited = 0;
                settleNeed = Config.menuSettleTicks();
                phase = Phase.PRICE_WAIT;
            }
            case PRICE_WAIT -> {
                waited++;
                HandledScreen<?> hs = container(mc);
                if (hs != null && !isConfirm(hs) && top(hs) >= 45 && waited >= settleNeed) {
                    long m = marketMin(hs, norm(mc.player.getName().getString()));
                    startSelling(mc, priceFrom(m));
                } else if (waited > Config.menuWaitTicks()) {
                    startSelling(mc, priceFrom(0));
                }
            }
            case SELLING -> {
                if (MotionBlurSeller.running) return;
                if (!MotionBlurSeller.finishedOk) {
                    stop("Продажа остановлена, автопокупка тоже.");
                    return;
                }
                rounds++;
                purchased = 0;
                roundSpent = 0;
                Config.statRounds++;
                Config.save();
                if (!auto && Config.maxRounds > 0 && rounds >= Config.maxRounds) {
                    stop("Выполнено кругов: " + rounds + ". Остановлено.");
                    return;
                }
                phase = Phase.PAUSE;
                timer = Config.phasePauseTicks();
            }
            case PAUSE -> {
                if (--timer <= 0) phase = Phase.SEARCH;
            }
        }
    }

    /** true, если игрок сам закрыл аукцион и мод остановился. */
    private static boolean userClosedCheck(MinecraftClient mc) {
        if (container(mc) != null) {
            closedTicks = 0;
            return false;
        }
        if (mc.currentScreen instanceof ChatScreen || mc.currentScreen != null) return false;
        if (!menuSeen || !Config.stopOnClose) return false;
        if (++closedTicks > Config.closeGraceTicks()) {
            stop("Аукцион закрыт — автопокупка остановлена.");
            return true;
        }
        return false;
    }

    private static void finishBuy(MinecraftClient mc) {
        directSell = !(auto || Config.sellPriceMode == 2);
        phase = Phase.PRICE_PAUSE;
        timer = Config.phasePauseTicks();
    }

    private static void startSelling(MinecraftClient mc, long unit) {
        if (container(mc) != null) mc.player.closeHandledScreen();
        if (unit <= 0) {
            stop("Не задана цена продажи. Остановлено.");
            return;
        }
        MotionBlurSeller.startBatch(AutoBuyer::matches, unit, Config.maxLots, purchased);
        phase = Phase.SELLING;
    }

    /** Лимит покупки автопилота: медианная цена за 1 шт. минус скидка. 0 — лотов мало, не покупаем. */
    private static long autoLimit(HandledScreen<?> hs, String player) {
        ScreenHandler h = hs.getScreenHandler();
        int top = top(hs);
        dbgNote = "";
        List<Double> prices = new ArrayList<>();
        for (int i = 0; i < top; i++) {
            ItemStack st = h.getSlot(i).getStack();
            if (st.isEmpty() || !matches(st)) continue;
            boolean stale = false, own = false;
            long price = 0;
            for (String line : lore(st)) {
                String nl = norm(line);
                if (nl.contains("не актуален") || nl.contains("продано")) stale = true;
                else if (nl.contains("цена") && price == 0) price = digits(line);
                else if (nl.contains("продавец") && !player.isEmpty() && nl.contains(player)) own = true;
            }
            if (stale || own || price <= 0) continue;
            prices.add((double) price / st.getCount());
        }
        if (prices.size() < Math.max(1, Config.apMinLots)) {
            dbgNote = "автопилот: лотов для оценки рынка " + prices.size() + ", нужно " + Config.apMinLots;
            return 0;
        }
        java.util.Collections.sort(prices);
        double med = prices.get(prices.size() / 2);
        if (Config.apBuyMode == 1) {
            double min = prices.get(0);
            if (med < min * (1 + Config.apMinGapPercent / 100.0)) {
                dbgNote = "автопилот: разрыв между минимумом и типичной ценой меньше " + Config.apMinGapPercent + "%";
                return 0;
            }
            return Math.max(0, Math.round(min * (1 + Config.apMinTolerancePercent / 100.0)));
        }
        dbgNote = "автопилот: типичная цена за шт. " + Math.round(med) + ", минимум " + Math.round(prices.get(0));
        return Math.max(0, Math.round(med * (1 - Config.apMarginPercent / 100.0)));
    }

    private static void debugReport() {
        if (!Config.debugMessages || tickCount - dbgLast < 400) return;
        dbgLast = tickCount;
        StringBuilder sb = new StringBuilder("Отладка: слотов с предметами " + dbgNonEmpty
                + ", совпало с «" + needle + "»: " + dbgMatch);
        if (dbgMatch == 0 && !dbgSample.isEmpty()) sb.append(" (названия не совпали, пример: ").append(dbgSample).append(")");
        if (dbgStale > 0) sb.append(", не актуальных ").append(dbgStale);
        if (dbgNoPrice > 0) sb.append(", цена не прочитана ").append(dbgNoPrice).append(" (строки: ").append(dbgLore).append(")");
        if (dbgBig > 0) sb.append(", больше цели ").append(dbgBig);
        if (dbgUsed > 0) sb.append(", уже пробовали ").append(dbgUsed);
        if (dbgPrice > 0) sb.append(", не подошло по цене/количеству ").append(dbgPrice).append(" (пример: ").append(dbgEx).append(")");
        sb.append(". Лимит за шт.: ").append(limit).append(", режим: ")
                .append(mode == 0 ? "по 1 шт." : mode == 1 ? "по " + n + " шт." : "любое количество");
        if (!dbgNote.isEmpty()) sb.append(". ").append(dbgNote);
        MotionBlurSeller.say(sb.toString());
    }

    /** true, если недавно кликали по лоту (для защитной остановки по сообщению «не хватает денег»). */
    public static boolean recentBuy() {
        return tickCount - lastBuyTick < 100;
    }

    /** Самая низкая цена за 1 шт. среди чужих лотов; 0, если таких нет. */
    private static long marketMin(HandledScreen<?> hs, String me) {
        ScreenHandler h = hs.getScreenHandler();
        int top = top(hs);
        double best = -1;
        for (int i = 0; i < top; i++) {
            ItemStack st = h.getSlot(i).getStack();
            if (st.isEmpty() || !matches(st)) continue;
            boolean stale = false, own = false;
            long price = 0;
            for (String line : lore(st)) {
                String nl = norm(line);
                if (nl.contains("не актуален") || nl.contains("продано")) stale = true;
                else if (nl.contains("цена") && price == 0) price = digits(line);
                else if (nl.contains("продавец") && !me.isEmpty() && nl.contains(me)) own = true;
            }
            if (stale || own || price <= 0) continue;
            double unit = (double) price / st.getCount();
            if (best < 0 || unit < best) best = unit;
        }
        return best < 0 ? 0 : Math.round(best);
    }

    /** Цена продажи за 1 шт. по рыночной минимуму с андеркатом и защитой от убытка. */
    private static long priceFrom(long market) {
        if (auto) {
            long avg = purchased > 0 ? Math.round((double) roundSpent / purchased) : limit;
            long fl = Math.round(avg * (1 + Config.apMinProfitPercent / 100.0));
            if (market <= 0) return Math.max(fl, Math.round(avg * (1 + Config.apNoCompMarkup / 100.0)));
            return Math.max(1, Math.max(fl, Math.round(market * (1 - Autopilot.undercutPct / 100.0))));
        }
        long floor = Math.max(Config.minSellPrice, Math.round(limit * (1 + Config.minProfitPercent / 100.0)));
        if (market <= 0) return Math.max(floor, Screens.sellUnit());
        long u = Config.undercutMode == 0
                ? market - Config.undercutAmount
                : Math.round(market * (1 - Config.undercutPercent / 100.0));
        return Math.max(1, Math.max(floor, u));
    }

    // ---------------- цель ----------------

    private static int remaining() {
        return stacks * stackSize + pieces - purchased;
    }

    private static boolean isDone() {
        int rem = remaining();
        return mode == 1 ? rem < n : rem <= 0;
    }

    // ---------------- чтение аукциона ----------------

    private static HandledScreen<?> container(MinecraftClient mc) {
        Screen s = mc.currentScreen;
        if (s instanceof HandledScreen<?> hs && !(s instanceof InventoryScreen) && !(s instanceof CreativeInventoryScreen)) {
            return hs;
        }
        return null;
    }

    private static int top(HandledScreen<?> hs) {
        return hs.getScreenHandler().slots.size() - 36;
    }

    private static List<String> lore(ItemStack st) {
        List<String> out = new ArrayList<>();
        LoreComponent lc = st.get(DataComponentTypes.LORE);
        if (lc != null) {
            for (Text t : lc.lines()) out.add(t.getString());
        }
        return out;
    }

    private static long digits(String s) {
        String d = s.replaceAll("[^0-9]", "");
        if (d.isEmpty() || d.length() > 15) return 0;
        return Long.parseLong(d);
    }

    private static boolean isConfirm(HandledScreen<?> hs) {
        ScreenHandler h = hs.getScreenHandler();
        boolean buy = false, cancel = false;
        int top = top(hs);
        for (int i = 0; i < top; i++) {
            ItemStack st = h.getSlot(i).getStack();
            if (st.isEmpty()) continue;
            String nm = norm(st.getName().getString());
            if (nm.contains("купить")) buy = true;
            if (nm.contains("отмена")) cancel = true;
        }
        return buy && cancel;
    }

    private static void clickConfirm(MinecraftClient mc, HandledScreen<?> hs) {
        ScreenHandler h = hs.getScreenHandler();
        int top = top(hs);
        for (int i = 0; i < top; i++) {
            ItemStack st = h.getSlot(i).getStack();
            if (!st.isEmpty() && norm(st.getName().getString()).contains("купить")) {
                mc.interactionManager.clickSlot(h.syncId, i, 0, SlotActionType.PICKUP, mc.player);
                return;
            }
        }
    }

    private static void detectStack(HandledScreen<?> hs) {
        if (stackDetected) return;
        ScreenHandler h = hs.getScreenHandler();
        int top = top(hs);
        for (int i = 0; i < top; i++) {
            ItemStack st = h.getSlot(i).getStack();
            if (!st.isEmpty() && matches(st)) {
                stackSize = Math.max(1, st.getMaxCount());
                stackDetected = true;
                return;
            }
        }
    }

    private static Lot findBest(HandledScreen<?> hs) {
        budgetBlocked = false;
        dbgNonEmpty = 0; dbgMatch = 0; dbgStale = 0; dbgNoPrice = 0; dbgBig = 0; dbgUsed = 0; dbgPrice = 0;
        dbgSample = ""; dbgEx = ""; dbgLore = "";
        ScreenHandler h = hs.getScreenHandler();
        int top = top(hs);
        int rem = remaining();
        Lot best = null;
        double bestUnit = Double.MAX_VALUE;
        for (int i = 0; i < top; i++) {
            ItemStack st = h.getSlot(i).getStack();
            if (st.isEmpty()) continue;
            dbgNonEmpty++;
            if (!matches(st)) {
                if (dbgSample.isEmpty()) dbgSample = "слот " + i + ": «" + st.getName().getString() + "»";
                continue;
            }
            dbgMatch++;
            boolean stale = false;
            long price = 0;
            String seller = "";
            for (String line : lore(st)) {
                String nl = norm(line);
                if (nl.contains("не актуален") || nl.contains("продано")) stale = true;
                else if (nl.contains("цена") && price == 0) price = digits(line);
                else if (nl.contains("продавец")) seller = nl;
            }
            if (stale) {
                dbgStale++;
                continue;
            }
            if (price <= 0) {
                dbgNoPrice++;
                if (dbgLore.isEmpty()) dbgLore = String.join(" / ", lore(st));
                continue;
            }
            int cnt = st.getCount();
            if (cnt > rem) {
                dbgBig++;
                continue;
            }
            String key = i + "|" + cnt + "|" + price + "|" + seller;
            if (used.contains(key)) {
                dbgUsed++;
                continue;
            }
            boolean ok = switch (mode) {
                case 0 -> cnt == 1 && price <= limit;
                case 1 -> cnt == n && price <= limit * n;
                default -> price <= limit * cnt;
            };
            if (!ok) {
                dbgPrice++;
                if (dbgEx.isEmpty()) dbgEx = "x" + cnt + ", цена " + price + " (за шт. " + (price / cnt) + ")";
                continue;
            }
            if (maxSpend > 0 && spent + price > maxSpend) {
                budgetBlocked = true;
                continue;
            }
            double unit = (double) price / cnt;
            if (unit < bestUnit) {
                bestUnit = unit;
                best = new Lot(i, cnt, price, key);
            }
        }
        return best;
    }

    // ---------------- сравнение предметов ----------------

    public static String norm(String s) {
        return s.toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("\\s+", " ").trim();
    }

    public static boolean matches(ItemStack s) {
        return !s.isEmpty() && !needle.isEmpty() && norm(s.getName().getString()).contains(needle);
    }

    private static int countMatching(PlayerInventory inv) {
        int c = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getStack(i);
            if (matches(s)) c += s.getCount();
        }
        return c;
    }
}
