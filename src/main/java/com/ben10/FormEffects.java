package com.ben10;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

/** Эффекты превращения и возврата (пиксельный аниме-стиль). */
public final class FormEffects {
    private FormEffects() {
    }

    public static void transform(ServerWorld w, ServerPlayerEntity p, Alien a) {
        double x = p.getX(), y = p.getY(), z = p.getZ();
        String own = a.fx;

        // двойная спираль: зелёный Омнитрикс + цвет пришельца
        for (int i = 0; i < 64; i++) {
            double ang = i * 0.34;
            double r = 1.3 - i * 0.012;
            double h = i * 0.036;
            Fx.at(w, "spark", "green", x + Math.cos(ang) * r, y + h, z + Math.sin(ang) * r, 1, 0, 0, 0);
            Fx.at(w, "spark", own, x + Math.cos(ang + Math.PI) * r, y + h, z + Math.sin(ang + Math.PI) * r, 1, 0, 0, 0);
            if (i % 8 == 0) {
                Fx.at(w, "star", "white", x + Math.cos(ang) * r, y + h, z + Math.sin(ang) * r, 1, 0, 0, 0);
            }
        }
        // столб света из пикселей
        for (int i = 0; i < 28; i++) {
            Fx.dir(w, "spark", "green", x, y + 0.1, z, (w.getRandom().nextDouble() - 0.5) * 0.15, 1.0, (w.getRandom().nextDouble() - 0.5) * 0.15, 0.5 + w.getRandom().nextDouble() * 0.5);
        }
        // аниме-вспышка: звёзды и штрихи скорости
        Fx.at(w, "star", "white", x, y + 1.0, z, 4, 0.2, 0.5, 0.2);
        Fx.burst(w, "slash", "white", x, y + 1.0, z, 26, 0.75);
        Fx.burst(w, "slash", "green", x, y + 1.0, z, 26, 0.55);
        Fx.burst(w, "star", own, x, y + 1.0, z, 18, 0.35);
        Fx.burst(w, "spark", "yellow", x, y + 1.0, z, 30, 0.6);
        Fx.ring(w, "spark", "green", x, y + 0.15, z, 0.6, 40, 0.5, 0.02);
        Fx.ring(w, "slash", own, x, y + 0.4, z, 0.8, 24, 0.7, 0.03);
        w.spawnParticles(ParticleTypes.FLASH, x, y + 1.0, z, 1, 0, 0, 0, 0);

        LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(w);
        if (bolt != null) {
            bolt.refreshPositionAfterTeleport(x, y, z);
            bolt.setCosmetic(true);
            w.spawnEntity(bolt);
        }
        Sfx.play(w, x, y, z, Sfx.TRANSFORM_A, 1.4F, 0.9F);
        Sfx.play(w, x, y, z, Sfx.TRANSFORM_B, 1.0F, 1.2F);
        Sfx.play(w, x, y, z, Sfx.TRANSFORM_C, 0.8F, 1.5F);
        switch (a) {
            case HEATBLAST -> Sfx.play(w, x, y, z, Sfx.FIRE_BLAST, 1.0F, 0.8F);
            case FOURARMS -> Sfx.play(w, x, y, z, Sfx.GOLEM, 1.2F, 0.6F);
            case XLR8 -> Sfx.play(w, x, y, z, Sfx.ROCKET, 1.0F, 1.4F);
            case DIAMONDHEAD -> Sfx.play(w, x, y, z, Sfx.CHIME, 1.4F, 0.8F);
            case STINKFLY -> Sfx.play(w, x, y, z, Sfx.BEE, 1.0F, 0.7F);
            case WILDMUTT -> Sfx.play(w, x, y, z, Sfx.GROWL, 1.2F, 0.8F);
            case RIPJAWS -> Sfx.play(w, x, y, z, Sfx.SPLASH, 1.4F, 0.7F);
            case GHOSTFREAK -> Sfx.play(w, x, y, z, Sfx.GHOST, 1.2F, 0.6F);
            case CANNONBOLT -> Sfx.play(w, x, y, z, Sfx.SLAM, 1.2F, 0.5F);
        }
    }

    public static void revert(ServerWorld w, ServerPlayerEntity p, Alien a, boolean timeout) {
        double x = p.getX(), y = p.getY(), z = p.getZ();
        String c = timeout ? "red" : "green";
        for (int i = 0; i < 44; i++) {
            double ang = i * 0.4;
            double r = 0.3 + i * 0.02;
            Fx.at(w, "spark", c, x + Math.cos(ang) * r, y + 2.0 - i * 0.045, z + Math.sin(ang) * r, 1, 0, 0, 0);
        }
        Fx.burst(w, "slash", c, x, y + 1.0, z, 16, 0.5);
        Fx.burst(w, "star", "white", x, y + 1.0, z, 8, 0.25);
        Fx.burst(w, "spark", a.fx, x, y + 1.0, z, 20, 0.4);
        w.spawnParticles(ParticleTypes.POOF, x, y + 1.0, z, 18, 0.4, 0.8, 0.4, 0.05);
        Sfx.play(w, x, y, z, timeout ? Sfx.TIMEOUT : Sfx.REVERT, 1.0F, timeout ? 1.0F : 0.9F);
    }
}
