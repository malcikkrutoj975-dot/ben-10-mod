package com.ben10;

import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Все формы Омнитрикса. Порядок = порядок в меню выбора. */
public enum Alien {
    //          id            цвет      время(тик) КД1  КД2  прозрачная  цвет частиц
    HEATBLAST("heatblast", 0xFF7A18, 1500, 2, 120, false, "orange"),
    FOURARMS("fourarms", 0xE63C32, 1800, 50, 80, false, "red"),
    XLR8("xlr8", 0x46A0FF, 1500, 30, 220, false, "blue"),
    DIAMONDHEAD("diamondhead", 0x50EBBE, 1800, 12, 200, false, "cyan"),
    STINKFLY("stinkfly", 0x96DC46, 1500, 14, 160, true, "lime"),
    WILDMUTT("wildmutt", 0xE87A28, 1500, 20, 200, false, "yellow"),
    RIPJAWS("ripjaws", 0x3C8CD2, 1500, 30, 180, false, "blue"),
    GHOSTFREAK("ghostfreak", 0xB48CFF, 1500, 40, 240, true, "purple"),
    CANNONBOLT("cannonbolt", 0xF0C020, 1800, 45, 160, false, "yellow");

    public final String id;
    public final int color;
    public final int durationTicks;
    public final int cooldown1;
    public final int cooldown2;
    public final boolean translucent;
    public final String fx;

    Alien(String id, int color, int durationTicks, int cooldown1, int cooldown2, boolean translucent, String fx) {
        this.id = id;
        this.color = color;
        this.durationTicks = durationTicks;
        this.cooldown1 = cooldown1;
        this.cooldown2 = cooldown2;
        this.translucent = translucent;
        this.fx = fx;
    }

    public static Alien byIndex(int i) {
        Alien[] v = values();
        return i >= 0 && i < v.length ? v[i] : null;
    }

    public static Alien byId(String id) {
        for (Alien a : values()) {
            if (a.id.equalsIgnoreCase(id)) return a;
        }
        return null;
    }

    public Text displayName() {
        return Text.translatable("alien.ben10." + id);
    }

    public Text abilityName(int slot) {
        return Text.translatable("alien.ben10." + id + ".ability" + (slot + 1));
    }

    public Identifier texture() {
        return Ben10Mod.id("textures/entity/alien/" + id + ".png");
    }

    public Identifier glowTexture() {
        return Ben10Mod.id("textures/entity/alien/" + id + "_glow.png");
    }

    public Identifier icon() {
        return Ben10Mod.id("textures/gui/alien/" + id + ".png");
    }
}
