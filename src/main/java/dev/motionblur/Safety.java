/* Copyright (c) 2026 MotionBlur. All rights reserved. */
package dev.motionblur;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;

/** Защитные остановки. Каждая включается и выключается галочкой в настройках. */
public final class Safety {
    private static int counter;

    private Safety() {}

    public static void tick(MinecraftClient mc) {
        if (!AutoBuyer.running && !MotionBlurSeller.running) return;
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) return;

        if (Config.stopOnDeath && (mc.currentScreen instanceof DeathScreen || p.isDead() || p.getHealth() <= 0)) {
            MotionBlurClient.stopAll("Вы умерли — остановлено.");
            return;
        }
        if (Config.stopOnLowHealth && p.getMaxHealth() > 0
                && p.getHealth() / p.getMaxHealth() * 100f < Config.lowHealthPercent) {
            MotionBlurClient.stopAll("Низкое здоровье — остановлено.");
            return;
        }
        if (Config.stopOnPlayerNear && (++counter % 10 == 0)) {
            double r2 = (double) Config.playerNearRadius * Config.playerNearRadius;
            for (AbstractClientPlayerEntity o : mc.world.getPlayers()) {
                if (o == p) continue;
                if (o.squaredDistanceTo(p) <= r2) {
                    MotionBlurClient.stopAll("Рядом игрок " + o.getName().getString() + " — остановлено.");
                    return;
                }
            }
        }
    }

    public static void onMessage(String text) {
        if (!Config.stopOnNoMoney || !AutoBuyer.running || !AutoBuyer.recentBuy()) return;
        String t = AutoBuyer.norm(text);
        for (String k : Config.noMoneyText.split(",")) {
            String key = AutoBuyer.norm(k);
            if (!key.isEmpty() && t.contains(key)) {
                MotionBlurClient.stopAll("Не хватает денег — остановлено.");
                return;
            }
        }
    }
}
