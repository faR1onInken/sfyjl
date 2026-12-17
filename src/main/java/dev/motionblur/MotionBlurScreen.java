/* Copyright (c) 2026 MotionBlur. All rights reserved. */
package dev.motionblur;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class MotionBlurScreen extends Screen {
    private static final int ROW_H = 18;

    private record Entry(Item item, ItemStack stack, String name, String norm) {}

    private final List<Entry> all = new ArrayList<>();
    private List<Entry> filtered = new ArrayList<>();
    private Entry selected;
    private int scroll;

    private TextFieldWidget search, amountField, priceField, lotsField;
    private int listX, listY, listW, listH, rx;
    private String status = "";

    public MotionBlurScreen() {
        super(Text.literal("MotionBlur"));
        for (Item it : Registries.ITEM) {
            if (it == Items.AIR) continue;
            ItemStack st = new ItemStack(it);
            String name = st.getName().getString();
            String id = Registries.ITEM.getId(it).getPath().replace('_', ' ');
            all.add(new Entry(it, st, name, norm(name) + " " + norm(id)));
        }
        all.sort(Comparator.comparing(Entry::name));
    }

    private static String norm(String s) {
        return s.toLowerCase(Locale.ROOT).replace('ё', 'е');
    }

    @Override
    protected void init() {
        listX = 10;
        listY = 46;
        listW = width / 2 - 15;
        listH = height - listY - 10;
        rx = width / 2 + 5;
        int pw = Math.min(width / 2 - 15, 170);

        search = new TextFieldWidget(textRenderer, listX, 14, listW, 18, Text.literal("Поиск"));
        search.setPlaceholder(Text.literal("Поиск (например: голова дракона)"));
        search.setMaxLength(60);
        search.setChangedListener(s -> refilter());
        addDrawableChild(search);

        amountField = numField(rx, 95, pw, MotionBlurSeller.lastAmount, s -> MotionBlurSeller.lastAmount = s);
        priceField = numField(rx, 130, pw, MotionBlurSeller.lastPrice, s -> MotionBlurSeller.lastPrice = s);
        lotsField = numField(rx, 165, pw, MotionBlurSeller.lastLots, s -> MotionBlurSeller.lastLots = s);

        addDrawableChild(ButtonWidget.builder(Text.literal("Старт"), b -> start())
                .dimensions(rx, 225, pw / 2 - 2, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Стоп"), b -> {
            MotionBlurSeller.stop("Остановлено.");
            status = "Остановлено";
        }).dimensions(rx + pw / 2 + 2, 225, pw / 2 - 2, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Настройки"), b -> client.setScreen(Screens.sellSettings(this)))
                .dimensions(rx, 252, pw, 20).build());

        setInitialFocus(search);
        refilter();
    }

    private TextFieldWidget numField(int x, int y, int w, String initial, Consumer<String> saver) {
        TextFieldWidget f = new TextFieldWidget(textRenderer, x, y, w, 18, Text.literal(""));
        f.setTextPredicate(s -> s.matches("\\d{0,12}"));
        f.setText(initial);
        f.setChangedListener(saver);
        addDrawableChild(f);
        return f;
    }

    private void refilter() {
        String q = norm(search.getText().trim());
        String[] tokens = q.isEmpty() ? new String[0] : q.split("\\s+");
        List<Entry> res = new ArrayList<>();
        for (Entry e : all) {
            boolean ok = true;
            for (String t : tokens) {
                if (!e.norm().contains(t)) {
                    ok = false;
                    break;
                }
            }
            if (ok) res.add(e);
        }
        filtered = res;
        scroll = 0;
    }

    private int maxScroll() {
        return Math.max(0, filtered.size() - listH / ROW_H);
    }

    private static long parse(TextFieldWidget f) {
        try {
            return f.getText().isEmpty() ? 0 : Long.parseLong(f.getText());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void start() {
        if (selected == null) {
            status = "Выберите предмет в списке";
            return;
        }
        long amount = parse(amountField);
        long price = parse(priceField);
        long lots = parse(lotsField);
        int max = selected.stack().getMaxCount();
        if (amount < 1 || amount > max) {
            status = "Кол-во в лоте: от 1 до " + max;
            return;
        }
        if (price < 1) {
            status = "Укажите цену за 1 шт.";
            return;
        }
        if (lots < 1 || lots > Config.maxLots) {
            status = "Кол-во лотов: от 1 до " + Config.maxLots;
            return;
        }
        MotionBlurSeller.start(selected.item(), (int) amount, price, (int) lots);
        close();
    }

    private boolean inList(double mx, double my) {
        return mx >= listX && mx < listX + listW && my >= listY && my < listY + listH;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (button == 0 && inList(mx, my)) {
            int idx = scroll + (int) ((my - listY) / ROW_H);
            if (idx >= 0 && idx < filtered.size()) {
                selected = filtered.get(idx);
                status = "";
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (inList(mx, my)) {
            scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(v) * 3));
            return true;
        }
        return super.mouseScrolled(mx, my, h, v);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);

        ctx.drawTextWithShadow(textRenderer, "Найдено: " + filtered.size(), listX, 35, 0xAAAAAA);
        ctx.fill(listX, listY, listX + listW, listY + listH, 0xA0000000);

        int rows = listH / ROW_H;
        ctx.enableScissor(listX, listY, listX + listW, listY + listH);
        for (int i = 0; i < rows; i++) {
            int idx = scroll + i;
            if (idx >= filtered.size()) break;
            Entry e = filtered.get(idx);
            int y = listY + i * ROW_H;
            if (e == selected) {
                ctx.fill(listX, y, listX + listW, y + ROW_H, 0x6000C800);
            } else if (inList(mx, my) && my >= y && my < y + ROW_H) {
                ctx.fill(listX, y, listX + listW, y + ROW_H, 0x30FFFFFF);
            }
            ctx.drawItem(e.stack(), listX + 2, y + 1);
            ctx.drawTextWithShadow(textRenderer, e.name(), listX + 24, y + 5, 0xFFFFFF);
        }
        ctx.disableScissor();

        ctx.drawTextWithShadow(textRenderer, "MotionBlur", rx, 6, 0x66CCFF);
        ctx.drawTextWithShadow(textRenderer, "Выбрано:", rx, 30, 0xAAAAAA);
        if (selected != null) {
            ctx.drawItem(selected.stack(), rx, 42);
            ctx.drawTextWithShadow(textRenderer, selected.name(), rx + 22, 47, 0xFFFFFF);
        } else {
            ctx.drawTextWithShadow(textRenderer, "— ничего —", rx, 47, 0x888888);
        }

        ctx.drawTextWithShadow(textRenderer, "Кол-во в лоте", rx, 84, 0xFFFFFF);
        ctx.drawTextWithShadow(textRenderer, "Цена за 1 шт.", rx, 119, 0xFFFFFF);
        ctx.drawTextWithShadow(textRenderer, "Кол-во лотов (1-" + Config.maxLots + ")", rx, 154, 0xFFFFFF);

        long total = parse(priceField) * parse(amountField);
        ctx.drawTextWithShadow(textRenderer, "Цена лота: " + total, rx, 195, 0xFFD700);
        if (!status.isEmpty()) {
            ctx.drawTextWithShadow(textRenderer, status, rx, 210, 0xFF5555);
        }
        if (MotionBlurSeller.running) {
            ctx.drawTextWithShadow(textRenderer, "Сейчас работает", rx, 280, 0x55FF55);
        }
    }
}
