/* Copyright (c) 2026 MotionBlur. All rights reserved. */
package dev.motionblur;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** Универсальный экран параметров: слева список, справа объяснение выбранного параметра. */
public class ParamScreen extends Screen {
    public enum Kind { TEXT, CHOICE, ACTION }

    public static final class Param {
        final String label, desc;
        final Kind kind;
        String[] choices;
        boolean digits;
        Supplier<String> get;
        Consumer<String> set;
        Consumer<ParamScreen> action;

        Param(String label, String desc, Kind kind) {
            this.label = label;
            this.desc = desc;
            this.kind = kind;
        }
    }

    public record Btn(String label, Runnable run) {}

    // ---------- фабрики параметров ----------

    public static Param num(String label, String desc, int min, int max, IntSupplier g, IntConsumer s) {
        Param p = new Param(label, desc, Kind.TEXT);
        p.digits = true;
        p.get = () -> String.valueOf(g.getAsInt());
        p.set = v -> {
            try {
                s.accept(Math.max(min, Math.min(max, Integer.parseInt(v.trim()))));
            } catch (NumberFormatException ignored) {
            }
        };
        return p;
    }

    public static Param lng(String label, String desc, LongSupplier g, LongConsumer s) {
        Param p = new Param(label, desc, Kind.TEXT);
        p.digits = true;
        p.get = () -> String.valueOf(g.getAsLong());
        p.set = v -> {
            try {
                s.accept(Math.max(0, Long.parseLong(v.trim())));
            } catch (NumberFormatException ignored) {
            }
        };
        return p;
    }

    public static Param str(String label, String desc, Supplier<String> g, Consumer<String> s) {
        Param p = new Param(label, desc, Kind.TEXT);
        p.get = g;
        p.set = s;
        return p;
    }

    public static Param bool(String label, String desc, BooleanSupplier g, Consumer<Boolean> s) {
        Param p = new Param(label, desc, Kind.CHOICE);
        p.choices = new String[]{"ВЫКЛ", "ВКЛ"};
        p.get = () -> g.getAsBoolean() ? "ВКЛ" : "ВЫКЛ";
        p.set = v -> s.accept(v.equals("ВКЛ"));
        return p;
    }

    public static Param choice(String label, String desc, String[] choices, IntSupplier g, IntConsumer s) {
        Param p = new Param(label, desc, Kind.CHOICE);
        p.choices = choices;
        p.get = () -> choices[Math.max(0, Math.min(choices.length - 1, g.getAsInt()))];
        p.set = v -> {
            for (int i = 0; i < choices.length; i++) {
                if (choices[i].equals(v)) s.accept(i);
            }
        };
        return p;
    }

    public static Param action(String label, String desc, Supplier<String> text, Consumer<ParamScreen> a) {
        Param p = new Param(label, desc, Kind.ACTION);
        p.get = text;
        p.action = a;
        return p;
    }

    // ---------- экран ----------

    private static final int ROW = 26;

    private final Screen parent;
    private final List<Param> params;
    private final List<Btn> bottom;
    private final Supplier<String> info;
    private ClickableWidget[] widgets = new ClickableWidget[0];
    private int labelX, widgetX, widgetW, descX, descW, yTop, yBottom;
    private int scroll, descIdx;
    private Supplier<List<String>> overlay;

    public ParamScreen overlay(Supplier<List<String>> o) {
        this.overlay = o;
        return this;
    }

    public ParamScreen(Screen parent, String title, List<Param> params, List<Btn> bottom, Supplier<String> info) {
        super(Text.literal(title));
        this.parent = parent;
        this.params = params;
        this.bottom = bottom;
        this.info = info;
    }

    public Screen parentScreen() {
        return parent;
    }

    private static int indexOf(String[] arr, String v) {
        for (int i = 0; i < arr.length; i++) {
            if (arr[i].equals(v)) return i;
        }
        return 0;
    }

    @Override
    protected void init() {
        labelX = 10;
        widgetW = 140;
        int labelW = Math.min(250, width * 40 / 100);
        widgetX = labelX + labelW;
        descX = widgetX + widgetW + 16;
        descW = Math.max(80, width - descX - 10);
        yTop = 26;
        yBottom = height - 62;

        widgets = new ClickableWidget[params.size()];
        for (int i = 0; i < params.size(); i++) {
            Param p = params.get(i);
            ClickableWidget w;
            if (p.kind == Kind.TEXT) {
                TextFieldWidget tf = new TextFieldWidget(textRenderer, widgetX, 0, widgetW, 18, Text.literal(p.label));
                tf.setMaxLength(p.digits ? 15 : 120);
                if (p.digits) tf.setTextPredicate(s -> s.matches("\\d{0,15}"));
                tf.setText(p.get.get());
                tf.setChangedListener(p.set);
                w = tf;
            } else if (p.kind == Kind.CHOICE) {
                w = ButtonWidget.builder(Text.literal(p.get.get()), btn -> {
                    int idx = indexOf(p.choices, p.get.get());
                    p.set.accept(p.choices[(idx + 1) % p.choices.length]);
                    btn.setMessage(Text.literal(p.get.get()));
                }).dimensions(widgetX, 0, widgetW, 20).build();
            } else {
                w = ButtonWidget.builder(Text.literal(p.get.get()), btn -> p.action.accept(this))
                        .dimensions(widgetX, 0, widgetW, 20).build();
            }
            widgets[i] = w;
            addDrawableChild(w);
        }

        int count = bottom.size() + 1;
        int bw = Math.max(60, Math.min(150, (width - 20) / count - 6));
        int total = count * bw + (count - 1) * 6;
        int bx = width / 2 - total / 2;
        int by = height - 28;
        for (Btn b : bottom) {
            addDrawableChild(ButtonWidget.builder(Text.literal(b.label()), x -> b.run().run())
                    .dimensions(bx, by, bw, 20).build());
            bx += bw + 6;
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Назад"), x -> close())
                .dimensions(bx, by, bw, 20).build());

        scroll = Math.max(0, Math.min(scroll, maxScroll()));
        layout();
    }

    private int maxScroll() {
        return Math.max(0, params.size() * ROW - (yBottom - yTop));
    }

    private void layout() {
        for (int i = 0; i < widgets.length; i++) {
            int y = yTop + i * ROW - scroll;
            widgets[i].setY(y);
            widgets[i].visible = y >= yTop - 2 && y + 20 <= yBottom + 2;
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (my >= yTop && my < yBottom && mx < descX - 10) {
            scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(v) * 20));
            layout();
            return true;
        }
        return super.mouseScrolled(mx, my, h, v);
    }

    @Override
    public void close() {
        Config.save();
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title.getString(), width / 2, 8, 0xFFFFFF);

        int hovered = -1;
        if (my >= yTop && my < yBottom && mx < descX - 10) {
            int idx = (my - yTop + scroll) / ROW;
            if (idx >= 0 && idx < params.size()) hovered = idx;
        }
        if (hovered >= 0) {
            descIdx = hovered;
        } else {
            for (int i = 0; i < widgets.length; i++) {
                if (widgets[i] == getFocused()) descIdx = i;
            }
        }

        ctx.enableScissor(0, yTop, descX - 10, yBottom);
        for (int i = 0; i < params.size(); i++) {
            int y = yTop + i * ROW - scroll;
            if (y + 20 < yTop || y > yBottom) continue;
            ctx.drawTextWithShadow(textRenderer, params.get(i).label, labelX, y + 5, i == descIdx ? 0x55FFFF : 0xFFFFFF);
        }
        ctx.disableScissor();

        ctx.fill(descX - 6, yTop, width - 4, yBottom, 0x90000000);
        if (descIdx >= 0 && descIdx < params.size()) {
            Param p = params.get(descIdx);
            ctx.drawTextWithShadow(textRenderer, p.label, descX, yTop + 6, 0x55FFFF);
            int y = yTop + 22;
            for (OrderedText line : textRenderer.wrapLines(Text.literal(p.desc), descW)) {
                ctx.drawTextWithShadow(textRenderer, line, descX, y, 0xDDDDDD);
                y += 11;
            }
        }
        if (info != null) {
            ctx.drawTextWithShadow(textRenderer, info.get(), 10, height - 50, 0xFFD700);
        }
        if (overlay != null) {
            List<String> ls = overlay.get();
            for (int i = 0; i < ls.size() && i < 3; i++) {
                String s = ls.get(i);
                int col = i == 2 ? (Stats.profit() >= 0 ? 0x55FF55 : 0xFF5555) : 0xAAAAAA;
                ctx.drawTextWithShadow(textRenderer, s, width - 8 - textRenderer.getWidth(s), 2 + i * 9, col);
            }
        }
    }
}
