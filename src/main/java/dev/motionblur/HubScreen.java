/* Copyright (c) 2026 MotionBlur. All rights reserved. */
package dev.motionblur;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class HubScreen extends Screen {
    public HubScreen() {
        super(Text.literal("MotionBlur"));
    }

    @Override
    protected void init() {
        int w = 240;
        int x = width / 2 - w / 2;
        int y = height / 2 - 60;
        addDrawableChild(ButtonWidget.builder(Text.literal("MotionBlur — продажа"),
                b -> client.setScreen(new MotionBlurScreen())).dimensions(x, y, w, 24).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("MotionBlur — автопокупка и перепродажа"),
                b -> client.setScreen(Screens.buyRun(this))).dimensions(x, y + 30, w, 24).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("MotionBlur — автопилот"),
                b -> client.setScreen(Screens.autopilot(this))).dimensions(x, y + 60, w, 24).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Остановить всё"),
                b -> MotionBlurClient.stopAll("Остановлено.")).dimensions(x, y + 90, w, 24).build());
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        int cx = width / 2;
        int y = height / 2 - 60;
        ctx.drawCenteredTextWithShadow(textRenderer, "MotionBlur", cx, y - 26, 0x66CCFF);
        ctx.drawCenteredTextWithShadow(textRenderer,
                "Продажа: " + (MotionBlurSeller.running ? "работает" : "выключена")
                        + "   |   Автопокупка: " + (AutoBuyer.running ? "работает" : "выключена"),
                cx, y + 126, 0xAAAAAA);
        java.util.List<String> ls = Stats.lines();
        for (int i = 0; i < ls.size(); i++) {
            String s = ls.get(i);
            int col = i == 2 ? (Stats.profit() >= 0 ? 0x55FF55 : 0xFF5555) : 0xAAAAAA;
            ctx.drawTextWithShadow(textRenderer, s, width - 8 - textRenderer.getWidth(s),
                    height - 36 + i * 11, col);
        }
    }
}
