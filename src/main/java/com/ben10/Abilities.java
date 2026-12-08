package com.ben10;

import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.RaycastContext;

import java.util.List;
import java.util.Optional;

/** Способности пришельцев. slot 0 = основная (клавиша X), slot 1 = ультимейт (клавиша C). */
public final class Abilities {
    private Abilities() {
    }

    public static void use(ServerPlayerEntity p, AlienManager.State s, int slot) {
        Alien a = s.active;
        if (a == null || s.abilityCd[slot] > 0 || !p.isAlive()) {
            return;
        }
        ServerWorld w = (ServerWorld) p.getWorld();
        boolean used = switch (a) {
            case HEATBLAST -> slot == 0 ? flamethrower(w, p) : inferno(w, p);
            case FOURARMS -> slot == 0 ? groundSlam(w, p) : superPunch(w, p);
            case XLR8 -> slot == 0 ? dash(w, p) : timeWarp(w, p);
            case DIAMONDHEAD -> slot == 0 ? crystalShards(w, p) : crystallize(w, p);
            case STINKFLY -> slot == 0 ? slimeShot(w, p) : sludgeBurst(w, p);
            case WILDMUTT -> slot == 0 ? pounce(w, p) : howl(w, p);
            case RIPJAWS -> slot == 0 ? bite(w, p) : tidalWave(w, p);
            case GHOSTFREAK -> slot == 0 ? phaseShift(w, p) : terror(w, p);
            case CANNONBOLT -> slot == 0 ? roll(w, p) : bounce(w, p);
        };
        if (used) {
            s.abilityCd[slot] = slot == 0 ? a.cooldown1 : a.cooldown2;
        }
    }

    // ================================================================= helpers
    private record Hit(Vec3d pos, LivingEntity entity, BlockHitResult block) {
    }

    private static Hit ray(ServerWorld w, ServerPlayerEntity p, Vec3d start, Vec3d dir, double range, double radius) {
        Vec3d end = start.add(dir.multiply(range));
        BlockHitResult bhr = w.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, p));
        boolean blockHit = bhr.getType() == HitResult.Type.BLOCK;
        double maxDist = blockHit ? bhr.getPos().distanceTo(start) : range;
        Box search = new Box(start, start.add(dir.multiply(maxDist))).expand(radius + 1.0);
        LivingEntity best = null;
        double bestDist = maxDist;
        Vec3d bestPos = null;
        List<LivingEntity> list = w.getEntitiesByClass(LivingEntity.class, search,
                en -> en != p && en.isAlive() && !en.isSpectator());
        for (LivingEntity e : list) {
            Box eb = e.getBoundingBox().expand(radius + e.getTargetingMargin());
            Optional<Vec3d> hit = eb.raycast(start, end);
            if (hit.isPresent()) {
                double d = start.distanceTo(hit.get());
                if (d < bestDist) {
                    bestDist = d;
                    best = e;
                    bestPos = hit.get();
                }
            }
        }
        if (best != null) {
            return new Hit(bestPos, best, null);
        }
        if (blockHit) {
            return new Hit(bhr.getPos(), null, bhr);
        }
        return new Hit(end, null, null);
    }

    private static void hurt(ServerPlayerEntity p, LivingEntity target, float amount) {
        target.damage(p.getDamageSources().playerAttack(p), amount);
    }

    private static void push(Entity e, Vec3d v) {
        e.setVelocity(e.getVelocity().add(v));
        e.velocityModified = true;
    }

    private static List<LivingEntity> around(ServerWorld w, ServerPlayerEntity p, double radius) {
        Vec3d c = p.getPos().add(0, p.getHeight() / 2.0, 0);
        return w.getEntitiesByClass(LivingEntity.class, new Box(c, c).expand(radius),
                en -> en != p && en.isAlive() && !en.isSpectator() && en.squaredDistanceTo(p) <= radius * radius);
    }

    private static List<LivingEntity> inPath(ServerWorld w, ServerPlayerEntity p, Vec3d dir, double length) {
        Box path = p.getBoundingBox().stretch(dir.multiply(length)).expand(0.8);
        return w.getEntitiesByClass(LivingEntity.class, path, en -> en != p && en.isAlive() && !en.isSpectator());
    }

    private static Vec3d horizontal(Vec3d v) {
        Vec3d h = new Vec3d(v.x, 0, v.z);
        return h.lengthSquared() < 1.0E-4 ? new Vec3d(0, 0, 1) : h.normalize();
    }

    private static Vec3d jitterDir(Vec3d dir, Random r, double amount) {
        return dir.add((r.nextDouble() - 0.5) * amount, (r.nextDouble() - 0.5) * amount, (r.nextDouble() - 0.5) * amount).normalize();
    }

    private static void breakSoft(ServerWorld w, ServerPlayerEntity p, BlockPos bp, float maxHardness) {
        BlockState st = w.getBlockState(bp);
        if (st.isAir()) {
            return;
        }
        float hard = st.getHardness(w, bp);
        if (hard >= 0.0F && hard <= maxHardness && w.canPlayerModifyAt(p, bp)) {
            w.breakBlock(bp, true, p);
        }
    }

    // ================================================================= HEATBLAST
    private static boolean flamethrower(ServerWorld w, ServerPlayerEntity p) {
        Vec3d dir = p.getRotationVec(1.0F);
        Vec3d eye = p.getEyePos();
        Vec3d origin = eye.add(dir.multiply(0.7)).add(0, -0.25, 0);
        Random r = p.getRandom();

        for (int i = 0; i < 7; i++) {
            Vec3d d = jitterDir(dir, r, 0.22);
            Fx.dir(w, "spark", Fx.pick(r, "orange", "orange", "yellow", "red"), origin, d, 0.45 + r.nextDouble() * 0.4);
        }
        if (p.age % 2 == 0) {
            Fx.dir(w, "star", "yellow", origin, jitterDir(dir, r, 0.2), 0.35);
        }
        if (p.age % 3 == 0) {
            Fx.dir(w, "slash", "orange", origin, jitterDir(dir, r, 0.15), 0.8);
            Vec3d d = jitterDir(dir, r, 0.3);
            w.spawnParticles(ParticleTypes.LARGE_SMOKE, origin.x, origin.y, origin.z, 0, d.x, d.y, d.z, 0.35);
        }
        if (p.age % 5 == 0) {
            Sfx.play(w, p.getX(), p.getY(), p.getZ(), Sfx.FLAME, 0.5F, 0.7F + r.nextFloat() * 0.3F);
        }
        if (p.age % 8 == 0) {
            for (LivingEntity e : around(w, p, 8.0)) {
                Vec3d to = e.getEyePos().subtract(eye);
                double dist = to.length();
                if (dist < 0.1 || dist > 7.5 || to.normalize().dotProduct(dir) < 0.88) {
                    continue;
                }
                e.setOnFireFor(5);
                hurt(p, e, 3.0F);
            }
            Hit h = ray(w, p, eye, dir, 6.0, 0.0);
            if (h.block() != null && r.nextInt(5) == 0 && w.getGameRules().getBoolean(GameRules.DO_FIRE_TICK)) {
                BlockPos fp = h.block().getBlockPos().offset(h.block().getSide());
                if (w.getBlockState(fp).isAir() && w.canPlayerModifyAt(p, fp)) {
                    BlockState fire = AbstractFireBlock.getState(w, fp);
                    if (fire.canPlaceAt(w, fp)) {
                        w.setBlockState(fp, fire);
                    }
                }
            }
        }
        return true;
    }

    private static boolean inferno(ServerWorld w, ServerPlayerEntity p) {
        double x = p.getX(), y = p.getY(), z = p.getZ();
        for (LivingEntity e : around(w, p, 8.0)) {
            Vec3d away = horizontal(e.getPos().subtract(p.getPos())).multiply(1.3).add(0, 0.5, 0);
            e.setOnFireFor(8);
            hurt(p, e, 8.0F);
            push(e, away);
        }
        Fx.at(w, "star", "white", x, y + 1.0, z, 3, 0.1, 0.3, 0.1);
        Fx.ring(w, "spark", "orange", x, y + 0.3, z, 1.0, 48, 0.95, 0.04);
        Fx.ring(w, "spark", "yellow", x, y + 0.4, z, 1.0, 40, 0.6, 0.08);
        Fx.ring(w, "slash", "red", x, y + 0.6, z, 1.0, 32, 0.8, 0.1);
        Fx.ring(w, "slash", "white", x, y + 0.8, z, 1.0, 20, 1.0, 0.05);
        Fx.burst(w, "star", "orange", x, y + 1.0, z, 24, 0.6);
        Fx.burst(w, "spark", "red", x, y + 1.0, z, 50, 0.7);
        w.spawnParticles(ParticleTypes.LAVA, x, y + 0.5, z, 20, 2.0, 0.3, 2.0, 0.0);
        w.spawnParticles(ParticleTypes.FLASH, x, y + 1.0, z, 1, 0, 0, 0, 0);
        Sfx.play(w, x, y, z, Sfx.FIRE_BLAST, 1.6F, 0.6F);
        Sfx.play(w, x, y, z, Sfx.FLAME, 1.2F, 0.5F);
        return true;
    }

    // ================================================================= FOUR ARMS
    private static boolean groundSlam(ServerWorld w, ServerPlayerEntity p) {
        double x = p.getX(), y = p.getY(), z = p.getZ();
        BlockState below = w.getBlockState(p.getBlockPos().down());
        if (below.isAir()) {
            below = Blocks.STONE.getDefaultState();
        }
        for (LivingEntity e : around(w, p, 6.0)) {
            Vec3d out = horizontal(e.getPos().subtract(p.getPos())).multiply(0.9).add(0, 0.7, 0);
            hurt(p, e, 7.0F);
            push(e, out);
        }
        BlockStateParticleEffect chunk = new BlockStateParticleEffect(ParticleTypes.BLOCK, below);
        for (int ring = 1; ring <= 4; ring++) {
            for (int i = 0; i < 20; i++) {
                double ang = i * Math.PI / 10.0;
                w.spawnParticles(chunk, x + Math.cos(ang) * ring * 1.3, y + 0.15, z + Math.sin(ang) * ring * 1.3, 3, 0.2, 0.1, 0.2, 0.15);
            }
        }
        Fx.at(w, "star", "white", x, y + 0.6, z, 3, 0.2, 0.2, 0.2);
        Fx.ring(w, "slash", "white", x, y + 0.2, z, 0.8, 36, 0.9, 0.03);
        Fx.ring(w, "spark", "red", x, y + 0.2, z, 0.8, 36, 0.7, 0.1);
        Fx.ring(w, "spark", "yellow", x, y + 0.3, z, 0.8, 24, 0.45, 0.2);
        Fx.burst(w, "star", "red", x, y + 0.5, z, 14, 0.5);
        Sfx.play(w, x, y, z, Sfx.SLAM, 1.4F, 0.6F);
        Sfx.play(w, x, y, z, Sfx.GOLEM, 1.2F, 0.5F);
        return true;
    }

    private static boolean superPunch(ServerWorld w, ServerPlayerEntity p) {
        Vec3d dir = p.getRotationVec(1.0F);
        double reach = 4.5 * p.getScale();
        Hit h = ray(w, p, p.getEyePos(), dir, reach, 0.4);
        Vec3d at = h.pos();
        if (h.entity() != null) {
            hurt(p, h.entity(), 16.0F);
            push(h.entity(), dir.multiply(2.2).add(0, 0.45, 0));
            Fx.impact(w, at, "red");
            Fx.burst(w, "slash", "yellow", at.x, at.y, at.z, 14, 0.9);
            Sfx.play(w, at.x, at.y, at.z, Sfx.PUNCH, 1.6F, 0.7F);
            Sfx.play(w, at.x, at.y, at.z, Sfx.SLAM, 1.0F, 1.0F);
        } else {
            if (h.block() != null) {
                breakSoft(w, p, h.block().getBlockPos(), 2.0F);
                Fx.impact(w, at, "white");
            }
            Fx.burst(w, "spark", "white", at.x, at.y, at.z, 10, 0.3);
            Sfx.play(w, at.x, at.y, at.z, Sfx.PUNCH, 1.0F, 0.9F);
        }
        Fx.dir(w, "slash", "white", p.getEyePos().add(dir.multiply(1.2)), dir, 0.5);
        return true;
    }

    // ================================================================= XLR8
    private static boolean dash(ServerWorld w, ServerPlayerEntity p) {
        Vec3d dir = horizontal(p.getRotationVec(1.0F));
        Vec3d start = p.getPos();
        for (LivingEntity e : inPath(w, p, dir, 6.0)) {
            hurt(p, e, 6.0F);
            push(e, dir.multiply(1.1).add(0, 0.35, 0));
            Fx.impact(w, e.getPos().add(0, 1.0, 0), "blue");
        }
        p.setVelocity(dir.x * 2.4, 0.15, dir.z * 2.4);
        p.velocityModified = true;
        p.fallDistance = 0.0F;
        for (int k = 0; k < 14; k++) {
            Vec3d q = start.add(dir.multiply(k * 0.5));
            Fx.at(w, "spark", "blue", q.x, q.y + 0.9, q.z, 4, 0.2, 0.5, 0.2);
            Fx.at(w, "spark", "white", q.x, q.y + 0.9, q.z, 2, 0.2, 0.5, 0.2);
            Fx.dir(w, "slash", "cyan", q.x, q.y + 0.9, q.z, -dir.x, 0, -dir.z, 0.3);
        }
        Fx.at(w, "star", "white", start.x, start.y + 1.0, start.z, 3, 0.2, 0.4, 0.2);
        Sfx.play(w, start.x, start.y, start.z, Sfx.WHOOSH, 1.3F, 1.6F);
        Sfx.play(w, start.x, start.y, start.z, Sfx.ROCKET, 0.8F, 1.8F);
        return true;
    }

    private static boolean timeWarp(ServerWorld w, ServerPlayerEntity p) {
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 160, 2, false, false, true));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 160, 2, false, false, true));
        double x = p.getX(), y = p.getY(), z = p.getZ();
        for (LivingEntity e : around(w, p, 8.0)) {
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 3));
            Fx.at(w, "star", "cyan", e.getX(), e.getY() + 1.0, e.getZ(), 2, 0.3, 0.5, 0.3);
        }
        for (int ring = 1; ring <= 4; ring++) {
            Fx.ring(w, "spark", ring % 2 == 0 ? "cyan" : "blue", x, y + 0.2 + ring * 0.15, z, ring * 1.2, 30, 0.2, 0.0);
        }
        Fx.ring(w, "slash", "white", x, y + 1.0, z, 0.5, 24, 0.9, 0.0);
        Fx.burst(w, "star", "white", x, y + 1.0, z, 14, 0.4);
        Fx.burst(w, "spark", "blue", x, y + 1.0, z, 40, 0.6);
        Sfx.play(w, x, y, z, Sfx.TRANSFORM_C, 1.2F, 2.0F);
        Sfx.play(w, x, y, z, Sfx.TRANSFORM_A, 1.0F, 1.8F);
        return true;
    }

    // ================================================================= DIAMONDHEAD
    private static boolean crystalShards(ServerWorld w, ServerPlayerEntity p) {
        Vec3d look = p.getRotationVec(1.0F);
        Vec3d start = p.getEyePos().add(look.multiply(0.5)).add(0, -0.2, 0);
        Random r = p.getRandom();
        for (int k = 0; k < 3; k++) {
            Vec3d dir = k == 0 ? look : jitterDir(look, r, 0.12);
            Hit h = ray(w, p, start, dir, 26.0, 0.25);
            Fx.line(w, "spark", "cyan", start, h.pos(), 0.35);
            Fx.line(w, "star", "white", start, h.pos(), 1.6);
            if (h.entity() != null) {
                hurt(p, h.entity(), 5.0F);
                push(h.entity(), dir.multiply(0.3));
            }
            if (h.entity() != null || h.block() != null) {
                Fx.impact(w, h.pos(), "cyan");
            }
        }
        Sfx.play(w, p.getX(), p.getY(), p.getZ(), Sfx.SHARD, 1.0F, 1.5F + r.nextFloat() * 0.4F);
        Sfx.play(w, p.getX(), p.getY(), p.getZ(), Sfx.CHIME, 0.6F, 1.8F);
        return true;
    }

    private static boolean crystallize(ServerWorld w, ServerPlayerEntity p) {
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 200, 2, false, false, true));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 120, 2, false, false, true));
        double x = p.getX(), y = p.getY(), z = p.getZ();
        for (LivingEntity e : around(w, p, 4.5)) {
            hurt(p, e, 5.0F);
            push(e, horizontal(e.getPos().subtract(p.getPos())).multiply(1.0).add(0, 0.4, 0));
        }
        for (int ring = 1; ring <= 3; ring++) {
            for (int i = 0; i < 18; i++) {
                double ang = i * Math.PI / 9.0;
                double px = x + Math.cos(ang) * ring * 1.4, pz = z + Math.sin(ang) * ring * 1.4;
                Fx.dir(w, "star", i % 2 == 0 ? "cyan" : "white", px, y + 0.2, pz, 0, 1, 0, 0.25);
                Fx.dir(w, "spark", "green", px, y + 0.2, pz, 0, 1, 0, 0.35);
            }
        }
        Fx.burst(w, "slash", "cyan", x, y + 1.0, z, 24, 0.7);
        Fx.burst(w, "star", "white", x, y + 1.0, z, 12, 0.3);
        w.spawnParticles(ParticleTypes.FLASH, x, y + 1.0, z, 1, 0, 0, 0, 0);
        Sfx.play(w, x, y, z, Sfx.CHIME, 1.6F, 0.7F);
        Sfx.play(w, x, y, z, Sfx.SHARD, 1.4F, 0.6F);
        return true;
    }

    // ================================================================= STINKFLY
    private static boolean slimeShot(ServerWorld w, ServerPlayerEntity p) {
        Vec3d dir = p.getRotationVec(1.0F);
        Vec3d start = p.getEyePos().add(dir.multiply(0.6)).add(0, -0.25, 0);
        Hit h = ray(w, p, start, dir, 22.0, 0.3);
        Fx.line(w, "spark", "lime", start, h.pos(), 0.3);
        Fx.line(w, "star", "green", start, h.pos(), 2.0);
        if (h.entity() != null) {
            LivingEntity t = h.entity();
            hurt(p, t, 3.0F);
            t.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 100, 1));
            t.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 1));
        }
        Fx.impact(w, h.pos(), "lime");
        w.spawnParticles(ParticleTypes.ITEM_SLIME, h.pos().x, h.pos().y, h.pos().z, 14, 0.3, 0.3, 0.3, 0.1);
        Sfx.play(w, p.getX(), p.getY(), p.getZ(), Sfx.SLIME, 1.0F, 1.3F);
        Sfx.play(w, h.pos().x, h.pos().y, h.pos().z, Sfx.SPLAT, 0.9F, 1.0F);
        return true;
    }

    private static boolean sludgeBurst(ServerWorld w, ServerPlayerEntity p) {
        double x = p.getX(), y = p.getY(), z = p.getZ();
        for (LivingEntity e : around(w, p, 7.0)) {
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 120, 1));
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 40, 0));
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 80, 1));
        }
        for (int ring = 1; ring <= 4; ring++) {
            Fx.ring(w, "spark", ring % 2 == 0 ? "lime" : "green", x, y + 0.5, z, ring * 0.8, 28, 0.2 + ring * 0.05, 0.02);
        }
        Fx.ring(w, "slash", "lime", x, y + 0.8, z, 0.6, 24, 0.8, 0.02);
        Fx.burst(w, "star", "lime", x, y + 1.0, z, 18, 0.35);
        w.spawnParticles(ParticleTypes.ITEM_SLIME, x, y + 1.0, z, 50, 1.5, 0.8, 1.5, 0.1);
        w.spawnParticles(ParticleTypes.SNEEZE, x, y + 0.8, z, 30, 1.8, 0.6, 1.8, 0.05);
        Sfx.play(w, x, y, z, Sfx.SLIME, 1.4F, 0.6F);
        Sfx.play(w, x, y, z, Sfx.SPLAT, 1.4F, 0.5F);
        return true;
    }

    // ================================================================= WILDMUTT
    private static boolean pounce(ServerWorld w, ServerPlayerEntity p) {
        Vec3d dir = horizontal(p.getRotationVec(1.0F));
        Vec3d start = p.getPos();
        for (LivingEntity e : inPath(w, p, dir, 5.0)) {
            hurt(p, e, 7.0F);
            push(e, dir.multiply(0.9).add(0, 0.4, 0));
            Fx.impact(w, e.getPos().add(0, 1.0, 0), "orange");
        }
        p.setVelocity(dir.x * 1.6, 0.6, dir.z * 1.6);
        p.velocityModified = true;
        p.fallDistance = 0.0F;
        for (int k = 0; k < 10; k++) {
            Vec3d q = start.add(dir.multiply(k * 0.5));
            Fx.at(w, "spark", "orange", q.x, q.y + 0.7, q.z, 3, 0.2, 0.4, 0.2);
            Fx.dir(w, "slash", "white", q.x, q.y + 0.7, q.z, -dir.x, 0, -dir.z, 0.4);
        }
        Fx.burst(w, "star", "yellow", start.x, start.y + 0.8, start.z, 6, 0.3);
        Sfx.play(w, start.x, start.y, start.z, Sfx.GROWL, 1.2F, 1.0F);
        Sfx.play(w, start.x, start.y, start.z, Sfx.WHOOSH, 1.0F, 1.3F);
        return true;
    }

    private static boolean howl(ServerWorld w, ServerPlayerEntity p) {
        double x = p.getX(), y = p.getY(), z = p.getZ();
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 160, 1, false, false, true));
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 160, 1, false, false, true));
        for (LivingEntity e : around(w, p, 10.0)) {
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 80, 1));
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 120, 1));
            Fx.at(w, "star", "yellow", e.getX(), e.getY() + 1.5, e.getZ(), 2, 0.2, 0.2, 0.2);
        }
        for (int ring = 0; ring < 4; ring++) {
            Fx.ring(w, "slash", ring % 2 == 0 ? "white" : "yellow", x, y + 1.0 + ring * 0.1, z, 0.8 + ring * 0.8, 28, 0.55 + ring * 0.1, 0.0);
        }
        Fx.burst(w, "star", "orange", x, y + 1.5, z, 16, 0.35);
        Fx.burst(w, "spark", "orange", x, y + 1.0, z, 30, 0.5);
        Sfx.play(w, x, y, z, Sfx.HOWL, 2.0F, 1.0F);
        return true;
    }

    // ================================================================= RIPJAWS
    private static boolean bite(ServerWorld w, ServerPlayerEntity p) {
        Vec3d dir = p.getRotationVec(1.0F);
        Hit h = ray(w, p, p.getEyePos(), dir, 3.8, 0.5);
        if (h.entity() != null) {
            hurt(p, h.entity(), 10.0F);
            p.heal(3.0F);
            Fx.impact(w, h.pos(), "red");
            Fx.burst(w, "slash", "white", h.pos().x, h.pos().y, h.pos().z, 10, 0.8);
            Sfx.play(w, h.pos().x, h.pos().y, h.pos().z, Sfx.BITE, 1.4F, 0.6F);
            Sfx.play(w, h.pos().x, h.pos().y, h.pos().z, Sfx.PUNCH, 1.0F, 1.2F);
        } else {
            Fx.burst(w, "spark", "white", h.pos().x, h.pos().y, h.pos().z, 8, 0.3);
            Sfx.play(w, p.getX(), p.getY(), p.getZ(), Sfx.PUNCH, 0.8F, 1.4F);
        }
        Vec3d mouth = p.getEyePos().add(dir.multiply(1.3));
        Fx.dir(w, "slash", "white", mouth, dir, 0.2);
        Fx.at(w, "star", "white", mouth.x, mouth.y, mouth.z, 2, 0.15, 0.15, 0.15);
        return true;
    }

    private static boolean tidalWave(ServerWorld w, ServerPlayerEntity p) {
        double x = p.getX(), y = p.getY(), z = p.getZ();
        for (LivingEntity e : around(w, p, 8.0)) {
            hurt(p, e, 4.0F);
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 1));
            push(e, horizontal(e.getPos().subtract(p.getPos())).multiply(1.4).add(0, 0.3, 0));
        }
        Fx.ring(w, "spark", "blue", x, y + 0.3, z, 1.0, 48, 0.9, 0.05);
        Fx.ring(w, "spark", "cyan", x, y + 0.5, z, 1.0, 40, 0.65, 0.12);
        Fx.ring(w, "slash", "white", x, y + 0.7, z, 1.0, 28, 0.9, 0.05);
        Fx.burst(w, "star", "cyan", x, y + 1.0, z, 16, 0.4);
        w.spawnParticles(ParticleTypes.SPLASH, x, y + 0.5, z, 120, 2.5, 0.4, 2.5, 0.2);
        w.spawnParticles(ParticleTypes.BUBBLE_POP, x, y + 0.8, z, 40, 2.0, 0.6, 2.0, 0.05);
        Sfx.play(w, x, y, z, Sfx.SPLASH, 1.6F, 0.6F);
        Sfx.play(w, x, y, z, Sfx.TRANSFORM_A, 0.8F, 0.5F);
        return true;
    }

    // ================================================================= GHOSTFREAK
    private static boolean phaseShift(ServerWorld w, ServerPlayerEntity p) {
        Vec3d look = p.getRotationVec(1.0F);
        double dist = 0.0;
        for (double d = 9.0; d >= 2.0; d -= 1.0) {
            Box moved = p.getBoundingBox().offset(look.multiply(d));
            if (w.isSpaceEmpty(p, moved)) {
                dist = d;
                break;
            }
        }
        if (dist <= 0.0) {
            Sfx.play(w, p.getX(), p.getY(), p.getZ(), Sfx.DENY, 0.8F, 0.6F);
            return false;
        }
        Vec3d from = p.getPos().add(0, 1.0, 0);
        Vec3d to = p.getPos().add(look.multiply(dist));
        Fx.line(w, "spark", "purple", from, to.add(0, 1.0, 0), 0.3);
        Fx.line(w, "star", "white", from, to.add(0, 1.0, 0), 1.2);
        Fx.burst(w, "slash", "purple", from.x, from.y, from.z, 14, 0.5);
        p.requestTeleport(to.x, to.y, to.z);
        p.fallDistance = 0.0F;
        Fx.burst(w, "star", "white", to.x, to.y + 1.0, to.z, 8, 0.3);
        Fx.burst(w, "spark", "purple", to.x, to.y + 1.0, to.z, 24, 0.5);
        Sfx.play(w, from.x, from.y, from.z, Sfx.GHOST, 1.0F, 1.4F);
        Sfx.play(w, to.x, to.y, to.z, Sfx.GHOST2, 1.0F, 1.2F);
        return true;
    }

    private static boolean terror(ServerWorld w, ServerPlayerEntity p) {
        double x = p.getX(), y = p.getY(), z = p.getZ();
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 100, 0, false, false, true));
        for (LivingEntity e : around(w, p, 9.0)) {
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 80, 0));
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 100, 1));
            e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 1));
            Fx.at(w, "star", "purple", e.getX(), e.getY() + 1.0, e.getZ(), 3, 0.3, 0.5, 0.3);
        }
        for (int ring = 0; ring < 4; ring++) {
            Fx.ring(w, "slash", ring % 2 == 0 ? "purple" : "white", x, y + 0.5 + ring * 0.4, z, 0.8, 24, 0.6 + ring * 0.12, 0.0);
        }
        Fx.burst(w, "star", "purple", x, y + 1.0, z, 18, 0.4);
        Fx.burst(w, "spark", "green", x, y + 1.0, z, 30, 0.45);
        w.spawnParticles(ParticleTypes.SOUL, x, y + 1.0, z, 40, 2.0, 0.8, 2.0, 0.05);
        Sfx.play(w, x, y, z, Sfx.TIMEOUT, 1.2F, 0.6F);
        Sfx.play(w, x, y, z, Sfx.GHOST, 1.2F, 0.5F);
        return true;
    }

    // ================================================================= CANNONBOLT
    private static boolean roll(ServerWorld w, ServerPlayerEntity p) {
        Vec3d dir = horizontal(p.getRotationVec(1.0F));
        Vec3d start = p.getPos();
        for (LivingEntity e : inPath(w, p, dir, 7.0)) {
            hurt(p, e, 9.0F);
            push(e, dir.multiply(1.6).add(0, 0.4, 0));
            Fx.impact(w, e.getPos().add(0, 1.0, 0), "yellow");
        }
        for (int k = 1; k <= 5; k++) {
            BlockPos bp = BlockPos.ofFloored(start.x + dir.x * k, start.y, start.z + dir.z * k);
            breakSoft(w, p, bp, 1.5F);
            breakSoft(w, p, bp.up(), 1.5F);
        }
        p.setVelocity(dir.x * 2.3, 0.1, dir.z * 2.3);
        p.velocityModified = true;
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 30, 1, false, false, false));
        for (int k = 0; k < 14; k++) {
            Vec3d q = start.add(dir.multiply(k * 0.5));
            Fx.at(w, "spark", "yellow", q.x, q.y + 0.8, q.z, 3, 0.3, 0.4, 0.3);
            Fx.at(w, "spark", "orange", q.x, q.y + 0.2, q.z, 2, 0.3, 0.1, 0.3);
            Fx.dir(w, "slash", "white", q.x, q.y + 0.8, q.z, -dir.x, 0, -dir.z, 0.35);
        }
        Fx.burst(w, "star", "yellow", start.x, start.y + 0.8, start.z, 8, 0.3);
        Sfx.play(w, start.x, start.y, start.z, Sfx.SLAM, 1.0F, 1.4F);
        Sfx.play(w, start.x, start.y, start.z, Sfx.WHOOSH, 1.3F, 0.9F);
        return true;
    }

    private static boolean bounce(ServerWorld w, ServerPlayerEntity p) {
        Vec3d dir = horizontal(p.getRotationVec(1.0F));
        double x = p.getX(), y = p.getY(), z = p.getZ();
        for (LivingEntity e : around(w, p, 4.0)) {
            hurt(p, e, 5.0F);
            push(e, horizontal(e.getPos().subtract(p.getPos())).multiply(1.0).add(0, 0.6, 0));
        }
        p.setVelocity(dir.x * 0.6, 1.4, dir.z * 0.6);
        p.velocityModified = true;
        p.fallDistance = 0.0F;
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 60, 2, false, false, true));
        Fx.ring(w, "spark", "yellow", x, y + 0.2, z, 0.8, 36, 0.8, 0.1);
        Fx.ring(w, "slash", "white", x, y + 0.3, z, 0.8, 24, 0.9, 0.05);
        Fx.burst(w, "star", "orange", x, y + 0.5, z, 12, 0.4);
        for (int i = 0; i < 16; i++) {
            Fx.dir(w, "slash", "yellow", x, y + 0.2, z, 0, -1, 0, 0.1);
        }
        Sfx.play(w, x, y, z, Sfx.SLAM, 1.2F, 0.8F);
        Sfx.play(w, x, y, z, Sfx.ROCKET, 0.8F, 0.7F);
        return true;
    }
}
