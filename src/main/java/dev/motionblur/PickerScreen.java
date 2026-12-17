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
import java.util.function.Consumer;

/** Выбор предмета для поиска: все предметы игры + свои названия (трапка, зелье ассасина и т.д.). */
public class PickerScreen extends Screen {
    private static final int ROW_H = 18;

    private record Entry(ItemStack stack, String name, String norm, boolean custom) {}

    private final Screen parent;
    private final Consumer<String> onPick;
    private final List<Entry> all = new ArrayList<>();
    private List<Entry> filtered = new ArrayList<>();
    private TextFieldWidget search;
    private int scroll, listX, listY, listW, listH;

    public PickerScreen(Screen parent, Consumer<String> onPick) {
        super(Text.literal("Выбор предмета"));
        this.parent = parent;
        this.onPick = onPick;
        build();
    }

    private void build() {
        all.clear();
        for (String c : Config.customItems) {
            all.add(new Entry(new ItemStack(Items.NAME_TAG), c, AutoBuyer.norm(c), true));
        }
        List<Entry> reg = new ArrayList<>();
        for (Item it : Registries.ITEM) {
            if (it == Items.AIR) continue;
            ItemStack st = new ItemStack(it);
            String name = st.getName().getString();
            reg.add(new Entry(st, name, AutoBuyer.norm(name) + " "
                    + AutoBuyer.norm(Registries.ITEM.getId(it).getPath().replace('_', ' ')), false));
        }
        reg.sort(Comparator.comparing(Entry::name));
        all.addAll(reg);
    }

    @Override
    protected void init() {
        listX = 10;
        listY = 42;
        listW = width - 20;
        listH = height - listY - 24;
        search = new TextFieldWidget(textRenderer, listX, 14, width - 190, 18, Text.literal("Поиск"));
        search.setPlaceholder(Text.literal("Поиск или своё название (например: трапка)"));
        search.setMaxLength(60);
        search.setChangedListener(s -> refilter());
        addDrawableChild(search);
        addDrawableChild(ButtonWidget.builder(Text.literal("Добавить в свой список"), b -> addCustom())
                .dimensions(width - 170, 13, 160, 20).build());
        setInitialFocus(search);
        refilter();
    }

    private void addCustom() {
        String t = search.getText().trim();
        if (t.isEmpty()) return;
        boolean dup = false;
        for (String c : Config.customItems) {
            if (c.equalsIgnoreCase(t)) dup = true;
        }
        if (!dup) {
            Config.customItems.add(t);
            Config.save();
            build();
            refilter();
        }
    }

    private void refilter() {
        String q = AutoBuyer.norm(search.getText());
        String[] tokens = q.isEmpty() ? new String[0] : q.split(" ");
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

    private boolean inList(double mx, double my) {
        return mx >= listX && mx < listX + listW && my >= listY && my < listY + listH;
    }

    private int maxScroll() {
        return Math.max(0, filtered.size() - listH / ROW_H);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (inList(mx, my)) {
            int idx = scroll + (int) ((my - listY) / ROW_H);
            if (idx >= 0 && idx < filtered.size()) {
                Entry e = filtered.get(idx);
                if (button == 0) {
                    onPick.accept(e.name());
                    Config.save();
                    client.setScreen(parent);
                } else if (button == 1 && e.custom()) {
                    Config.customItems.remove(e.name());
                    Config.save();
                    build();
                    refilter();
                }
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
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawTextWithShadow(textRenderer, "Найдено: " + filtered.size()
                + "   (★ — свои названия)", listX, 33, 0xAAAAAA);
        ctx.fill(listX, listY, listX + listW, listY + listH, 0xA0000000);
        int rows = listH / ROW_H;
        ctx.enableScissor(listX, listY, listX + listW, listY + listH);
        for (int i = 0; i < rows; i++) {
            int idx = scroll + i;
            if (idx >= filtered.size()) break;
            Entry e = filtered.get(idx);
            int y = listY + i * ROW_H;
            if (inList(mx, my) && my >= y && my < y + ROW_H) {
                ctx.fill(listX, y, listX + listW, y + ROW_H, 0x30FFFFFF);
            }
            ctx.drawItem(e.stack(), listX + 2, y + 1);
            ctx.drawTextWithShadow(textRenderer, (e.custom() ? "★ " : "") + e.name(), listX + 24, y + 5,
                    e.custom() ? 0xFFD700 : 0xFFFFFF);
        }
        ctx.disableScissor();
        ctx.drawTextWithShadow(textRenderer, "ЛКМ — выбрать, ПКМ по ★ — удалить из своего списка",
                listX, height - 16, 0x888888);
    }
}
