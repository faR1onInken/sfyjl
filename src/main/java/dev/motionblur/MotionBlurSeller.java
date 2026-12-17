/* Copyright (c) 2026 MotionBlur. All rights reserved. */
package dev.motionblur;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Predicate;

public final class MotionBlurSeller {
    private record Step(Runnable action, int delay, boolean click) {}

    public static String lastAmount = "1";
    public static String lastPrice = "";
    public static String lastLots = "1";

    public static boolean running;
    /** true, если пакетная продажа (для автопокупки) завершилась успешно. */
    public static boolean finishedOk;

    private static Predicate<ItemStack> matcher = s -> false;
    private static int amount;
    private static int lots;
    private static long pricePerUnit;
    private static boolean batch;
    private static int remaining;
    private static int retries;

    private static final ArrayDeque<Step> queue = new ArrayDeque<>();
    /** слот хотбара -> сколько штук там лежит (лот). */
    private static final LinkedHashMap<Integer, Integer> staged = new LinkedHashMap<>();
    private static long tickNow;
    private static long nextCycleAt;
    private static int waitTicks;
    private static boolean stopAfter;

    private MotionBlurSeller() {}

    // ---------------- запуск / остановка ----------------

    /** Обычная продажа (раздел MotionBlur): лоты по amount штук, повтор каждые N секунд. */
    public static void start(Item it, int amountPerLot, long price, int lotCount) {
        if (AutoBuyer.running) {
            say("Сначала остановите автопокупку.");
            return;
        }
        begin(s -> s.isOf(it), amountPerLot, price, lotCount, false, 0);
        msg("Запущено: " + new ItemStack(it).getName().getString() + " x" + amountPerLot
                + ", лотов: " + lotCount + ", цена лота: " + (price * amountPerLot));
    }

    /** Пакетная продажа купленного: продаёт стаки как есть, пока не выставит pieces штук. */
    public static void startBatch(Predicate<ItemStack> m, long unitPrice, int lotCount, int pieces) {
        begin(m, 0, unitPrice, lotCount, true, pieces);
        msg("Продажа купленного: " + pieces + " шт., цена за 1 шт.: " + unitPrice);
    }

    private static void begin(Predicate<ItemStack> m, int a, long price, int lotCount, boolean b, int pieces) {
        matcher = m;
        amount = a;
        pricePerUnit = price;
        lots = lotCount;
        batch = b;
        remaining = pieces;
        retries = 0;
        finishedOk = false;
        queue.clear();
        staged.clear();
        waitTicks = 0;
        stopAfter = false;
        nextCycleAt = tickNow + ((b || Config.startImmediately) ? 0 : Config.cycleTicks());
        running = true;
    }

    public static void stop(String reason) {
        boolean was = running;
        running = false;
        queue.clear();
        staged.clear();
        if (was) msg(reason);
    }

    private static void finishOk() {
        running = false;
        finishedOk = true;
        queue.clear();
        staged.clear();
        Config.save();
        msg("Продажа завершена.");
    }

    public static void msg(String s) {
        if (Config.chatMessages) say(s);
    }

    public static void say(String s) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) mc.player.sendMessage(Text.literal("[MotionBlur] " + s), false);
    }

    private static ClientPlayerEntity player(MinecraftClient mc) {
        if (mc.player == null || mc.interactionManager == null) {
            throw new IllegalStateException("Нет игрока");
        }
        return mc.player;
    }

    // ---------------- тик ----------------

    public static void tick(MinecraftClient mc) {
        tickNow++;
        if (!running) return;
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            stop("Остановлено: вы вышли из мира.");
            return;
        }
        if (mc.currentScreen != null && !(mc.currentScreen instanceof InventoryScreen)) return;

        try {
            if (queue.isEmpty()) {
                if (tickNow >= nextCycleAt) beginCycle(mc);
                return;
            }
            if (waitTicks > 0) {
                waitTicks--;
                return;
            }
            int budget = Config.clicksPerTick();
            while (budget-- > 0 && !queue.isEmpty() && waitTicks == 0) {
                Step s = queue.poll();
                s.action().run();
                waitTicks = s.delay();
                if (!s.click()) break;
            }
        } catch (Exception e) {
            stop("Ошибка: " + e);
        }
    }

    private static int handlerSlot(int invIndex) {
        return invIndex < 9 ? 36 + invIndex : invIndex;
    }

    private static void click(MinecraftClient mc, int slot, int button) {
        queue.add(new Step(() -> {
            ClientPlayerEntity p = player(mc);
            mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, slot, button,
                    SlotActionType.PICKUP, p);
        }, 0, true));
    }

    private static void beginCycle(MinecraftClient mc) {
        if (batch) beginBatchCycle(mc);
        else beginNormalCycle(mc);
    }

    // ---------------- обычный цикл (раздел продажи) ----------------

    private static void beginNormalCycle(MinecraftClient mc) {
        ClientPlayerEntity p = player(mc);
        PlayerInventory inv = p.getInventory();
        nextCycleAt = tickNow + Config.cycleTicks();

        if (!Config.retryUnsold) staged.clear();
        staged.entrySet().removeIf(e -> {
            ItemStack s = inv.getStack(e.getKey());
            return !(matcher.test(s) && s.getCount() == e.getValue());
        });

        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            if (inv.getStack(i).isEmpty()) free.add(i);
        }

        int[] counts = new int[36];
        int supply = 0;
        for (int s = 9; s < 36; s++) {
            ItemStack st = inv.getStack(s);
            if (matcher.test(st)) {
                counts[s] = st.getCount();
                supply += counts[s];
            }
        }

        int want = Math.max(0, lots - staged.size());
        int possible = supply / amount;
        int place = Math.min(Math.min(want, free.size()), possible);

        stopAfter = want > 0 && possible == 0;

        if (staged.isEmpty() && place == 0) {
            if (possible == 0) stop("Предметы закончились (меньше " + amount + " шт.). Остановлено.");
            else stop("Нет свободных слотов в хотбаре. Остановлено.");
            return;
        }

        if (place > 0) {
            queue.add(new Step(() -> mc.setScreen(new InventoryScreen(player(mc))), Config.screenDelay(), false));
            for (int k = 0; k < place; k++) {
                int target = free.get(k);
                int tSlot = handlerSlot(target);
                int need = amount;
                for (int s = 9; s < 36 && need > 0; s++) {
                    int n = counts[s];
                    if (n == 0) continue;
                    if (n <= need) {
                        click(mc, s, 0);
                        click(mc, tSlot, 0);
                        counts[s] = 0;
                        need -= n;
                    } else {
                        click(mc, s, 0);
                        for (int j = 0; j < need; j++) click(mc, tSlot, 1);
                        click(mc, s, 0);
                        counts[s] = n - need;
                        need = 0;
                    }
                }
                staged.put(target, amount);
            }
            queue.add(new Step(() -> player(mc).closeHandledScreen(), Config.screenDelay(), false));
        }
        queueSells(mc);
    }

    // ---------------- пакетный цикл (продажа купленного) ----------------

    private static void beginBatchCycle(MinecraftClient mc) {
        ClientPlayerEntity p = player(mc);
        PlayerInventory inv = p.getInventory();
        nextCycleAt = tickNow + Config.sellBatchPauseTicks();

        staged.entrySet().removeIf(e -> {
            ItemStack s = inv.getStack(e.getKey());
            return !(matcher.test(s) && s.getCount() == e.getValue());
        });

        List<Integer> hot = new ArrayList<>();
        List<Integer> free = new ArrayList<>();
        List<Integer> bag = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            ItemStack s = inv.getStack(i);
            if (s.isEmpty()) free.add(i);
            else if (matcher.test(s) && !staged.containsKey(i)) hot.add(i);
        }
        for (int i = 9; i < 36; i++) {
            if (matcher.test(inv.getStack(i))) bag.add(i);
        }

        if (staged.isEmpty() && (remaining <= 0 || (hot.isEmpty() && bag.isEmpty()))) {
            finishOk();
            return;
        }
        if (!staged.isEmpty()) {
            if (++retries > 6) {
                stop("Не удалось выставить предметы (аукцион не принял). Остановлено.");
                return;
            }
        } else {
            retries = 0;
        }

        int slotsLeft = Math.max(0, lots - staged.size());
        int rem = remaining;

        for (int h : hot) {
            if (slotsLeft <= 0 || rem <= 0) break;
            int cnt = inv.getStack(h).getCount();
            staged.put(h, cnt);
            Config.statListed += pricePerUnit * cnt;
            Config.statListedPcs += cnt;
            rem -= cnt;
            slotsLeft--;
        }

        if (slotsLeft > 0 && rem > 0 && !bag.isEmpty() && !free.isEmpty()) {
            queue.add(new Step(() -> mc.setScreen(new InventoryScreen(player(mc))), Config.screenDelay(), false));
            int fi = 0;
            for (int s : bag) {
                if (slotsLeft <= 0 || rem <= 0 || fi >= free.size()) break;
                int target = free.get(fi++);
                int cnt = inv.getStack(s).getCount();
                click(mc, s, 0);
                click(mc, handlerSlot(target), 0);
                staged.put(target, cnt);
                Config.statListed += pricePerUnit * cnt;
                Config.statListedPcs += cnt;
                rem -= cnt;
                slotsLeft--;
            }
            queue.add(new Step(() -> player(mc).closeHandledScreen(), Config.screenDelay(), false));
        }
        remaining = rem;

        if (staged.isEmpty()) {
            stop("Нет места в хотбаре для продажи. Остановлено.");
            return;
        }
        queueSells(mc);
    }

    // ---------------- команды продажи ----------------

    private static void queueSells(MinecraftClient mc) {
        List<Integer> toSell = new ArrayList<>(staged.keySet());
        for (int slot : toSell) {
            queue.add(new Step(() -> player(mc).getInventory().setSelectedSlot(slot), Config.slotDelay(), false));
            queue.add(new Step(() -> {
                ClientPlayerEntity pl = player(mc);
                int cnt = pl.getInventory().getStack(slot).getCount();
                if (cnt <= 0) return;
                long price = Config.pricePerLot ? pricePerUnit * cnt : pricePerUnit;
                String cmd = Config.command.replace("{price}", String.valueOf(price));
                if (cmd.startsWith("/")) cmd = cmd.substring(1);
                pl.networkHandler.sendChatCommand(cmd);
            }, Config.cmdDelay(), false));
        }
        final int count = toSell.size();
        queue.add(new Step(() -> {
            msg("Отправлено команд: " + count);
            if (stopAfter) stop("Предметы закончились. Остановлено.");
        }, 0, false));
    }
}
