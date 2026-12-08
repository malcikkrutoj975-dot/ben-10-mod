package com.ben10;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/** Помощники для пиксельных аниме-эффектов. */
public final class Fx {
    private Fx() {
    }

    public static String pick(Random r, String... colors) {
        return colors[r.nextInt(colors.length)];
    }

    /** Одна частица с заданной скоростью (count = 0 => дельта*speed это скорость). */
    public static void dir(ServerWorld w, String shape, String color, double x, double y, double z,
                           double dx, double dy, double dz, double speed) {
        w.spawnParticles(ModParticles.get(shape, color), x, y, z, 0, dx, dy, dz, speed);
    }

    public static void dir(ServerWorld w, String shape, String color, Vec3d pos, Vec3d d, double speed) {
        dir(w, shape, color, pos.x, pos.y, pos.z, d.x, d.y, d.z, speed);
    }

    /** Неподвижные частицы с разбросом. */
    public static void at(ServerWorld w, String shape, String color, double x, double y, double z,
                          int count, double sx, double sy, double sz) {
        w.spawnParticles(ModParticles.get(shape, color), x, y, z, count, sx, sy, sz, 0.0);
    }

    /** Взрыв во все стороны. */
    public static void burst(ServerWorld w, String shape, String color, double x, double y, double z, int n, double speed) {
        Random r = w.getRandom();
        for (int i = 0; i < n; i++) {
            double dx = r.nextGaussian(), dy = r.nextGaussian(), dz = r.nextGaussian();
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1.0E-4) {
                continue;
            }
            dir(w, shape, color, x, y, z, dx / len, dy / len, dz / len, speed * (0.4 + r.nextDouble() * 0.6));
        }
    }

    /** Горизонтальное кольцо, расходящееся наружу. */
    public static void ring(ServerWorld w, String shape, String color, double x, double y, double z,
                            double r0, int n, double speed, double up) {
        for (int i = 0; i < n; i++) {
            double ang = i * Math.PI * 2.0 / n;
            double c = Math.cos(ang), s = Math.sin(ang);
            dir(w, shape, color, x + c * r0, y, z + s * r0, c, up, s, speed);
        }
    }

    /** Линия из неподвижных частиц. */
    public static void line(ServerWorld w, String shape, String color, Vec3d from, Vec3d to, double step) {
        Vec3d d = to.subtract(from);
        double len = d.length();
        if (len < 0.01) {
            return;
        }
        Vec3d n = d.multiply(1.0 / len);
        for (double t = 0; t < len; t += step) {
            Vec3d q = from.add(n.multiply(t));
            at(w, shape, color, q.x, q.y, q.z, 1, 0, 0, 0);
        }
    }

    /** Аниме-«импакт»: звезда + штрихи скорости + искры. */
    public static void impact(ServerWorld w, Vec3d at, String color) {
        at(w, "star", "white", at.x, at.y, at.z, 2, 0.05, 0.05, 0.05);
        at(w, "star", color, at.x, at.y, at.z, 3, 0.25, 0.25, 0.25);
        burst(w, "slash", color, at.x, at.y, at.z, 12, 0.55);
        burst(w, "slash", "white", at.x, at.y, at.z, 6, 0.4);
        burst(w, "spark", color, at.x, at.y, at.z, 16, 0.45);
    }

    public static String colorOf(Alien a) {
        return a.fx;
    }
}
