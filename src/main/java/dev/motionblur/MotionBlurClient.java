/* Copyright (c) 2026 MotionBlur. All rights reserved. */
package dev.motionblur;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;

import java.util.Locale;

public class MotionBlurClient implements ClientModInitializer {
    private static boolean openNext;

    public static void stopAll(String reason) {
        AutoBuyer.stop(reason);
        MotionBlurSeller.stop(reason);
    }

    @Override
    public void onInitializeClient() {
        Config.load();

        ClientSendMessageEvents.ALLOW_CHAT.register(message -> {
            String m = message.trim().toLowerCase(Locale.ROOT);
            if (m.equals(".ahsell")) {
                openNext = true;
                return false;
            }
            if (m.equals(".ahstop") || m.equals(".ahsell stop")) {
                stopAll("Остановлено.");
                return false;
            }
            return true;
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> Safety.onMessage(message.getString()));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (openNext && mc.player != null) {
                openNext = false;
                mc.setScreen(new HubScreen());
            }
            Safety.tick(mc);
            MotionBlurSeller.tick(mc);
            AutoBuyer.tick(mc);
        });
    }
}
