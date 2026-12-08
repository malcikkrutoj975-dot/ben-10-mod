package com.ben10;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Пиксельные частицы: форма (spark/star/slash) x цвет. Текстуры серые, цвет задаётся в коде. */
public final class ModParticles {
    public static final String[] SHAPES = {"spark", "star", "slash"};
    public static final String[] COLORS = {"green", "lime", "orange", "red", "blue", "cyan", "white", "purple", "yellow"};

    private static final Map<String, SimpleParticleType> TYPES = new LinkedHashMap<>();

    static {
        for (String shape : SHAPES) {
            for (String color : COLORS) {
                String name = "px_" + shape + "_" + color;
                TYPES.put(name, Registry.register(Registries.PARTICLE_TYPE, Ben10Mod.id(name), FabricParticleTypes.simple(true)));
            }
        }
    }

    private ModParticles() {
    }

    /** Вызов нужен, чтобы сработал static-блок. */
    public static void register() {
    }

    public static SimpleParticleType get(String shape, String color) {
        SimpleParticleType t = TYPES.get("px_" + shape + "_" + color);
        return t != null ? t : TYPES.get("px_spark_white");
    }

    public static Map<String, SimpleParticleType> all() {
        return Collections.unmodifiableMap(TYPES);
    }

    public static float[] rgb(String color) {
        return switch (color) {
            case "green" -> new float[]{0.25F, 1.0F, 0.35F};
            case "lime" -> new float[]{0.7F, 1.0F, 0.2F};
            case "orange" -> new float[]{1.0F, 0.5F, 0.1F};
            case "red" -> new float[]{1.0F, 0.2F, 0.15F};
            case "blue" -> new float[]{0.3F, 0.65F, 1.0F};
            case "cyan" -> new float[]{0.3F, 1.0F, 0.85F};
            case "purple" -> new float[]{0.7F, 0.4F, 1.0F};
            case "yellow" -> new float[]{1.0F, 0.9F, 0.3F};
            default -> new float[]{1.0F, 1.0F, 1.0F};
        };
    }
}
