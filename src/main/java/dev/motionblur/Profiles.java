/* Copyright (c) 2026 MotionBlur. All rights reserved. */
package dev.motionblur;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/** Профили автопокупки: имя + набор настроек, хранятся в config/motionblur.json. */
public final class Profiles {
    private static final String[] KEYS = {
            "buyQuery", "buyLimit", "buyMode", "buyN", "buyStacks", "buyPieces",
            "sellPriceMode", "sellFixed", "sellPercent", "undercutMode", "undercutAmount",
            "undercutPercent", "minSellPrice", "minProfitPercent", "maxSpend"
    };

    private Profiles() {}

    private static String nameOf(String json) {
        try {
            return JsonParser.parseString(json).getAsJsonObject().get("name").getAsString();
        } catch (Exception e) {
            return null;
        }
    }

    public static List<String> names() {
        List<String> out = new ArrayList<>();
        for (String j : Config.profiles) {
            String n = nameOf(j);
            if (n != null) out.add(n);
        }
        return out;
    }

    public static boolean save(String name) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) {
            MotionBlurSeller.say("Введите имя профиля.");
            return false;
        }
        try {
            JsonObject o = new JsonObject();
            o.addProperty("name", n);
            for (String k : KEYS) {
                Field f = Config.class.getField(k);
                Class<?> t = f.getType();
                if (t == int.class) o.addProperty(k, f.getInt(null));
                else if (t == long.class) o.addProperty(k, f.getLong(null));
                else o.addProperty(k, (String) f.get(null));
            }
            delete(n);
            Config.profiles.add(o.toString());
            Config.save();
            MotionBlurSeller.say("Профиль «" + n + "» сохранён.");
            return true;
        } catch (Exception e) {
            MotionBlurSeller.say("Не удалось сохранить профиль: " + e);
            return false;
        }
    }

    public static boolean load(String name) {
        for (String j : Config.profiles) {
            if (!name.equals(nameOf(j))) continue;
            try {
                JsonObject o = JsonParser.parseString(j).getAsJsonObject();
                for (String k : KEYS) {
                    if (!o.has(k)) continue;
                    Field f = Config.class.getField(k);
                    Class<?> t = f.getType();
                    if (t == int.class) f.setInt(null, o.get(k).getAsInt());
                    else if (t == long.class) f.setLong(null, o.get(k).getAsLong());
                    else f.set(null, o.get(k).getAsString());
                }
                Config.save();
                return true;
            } catch (Exception e) {
                MotionBlurSeller.say("Не удалось загрузить профиль: " + e);
                return false;
            }
        }
        return false;
    }

    public static void delete(String name) {
        String n = name == null ? "" : name.trim();
        Config.profiles.removeIf(j -> n.equals(nameOf(j)));
        Config.save();
    }
}
