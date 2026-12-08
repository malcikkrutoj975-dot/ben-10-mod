package com.ben10.client;

import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;

/** Пиксельная частица: ступенчатое уменьшение, всегда яркая, цвет задан тинтом. */
public class PixelParticle extends SpriteBillboardParticle {
    private final SpriteProvider sprites;
    private final String shape;

    public PixelParticle(ClientWorld world, double x, double y, double z, double vx, double vy, double vz,
                         SpriteProvider sprites, float[] rgb, String shape) {
        super(world, x, y, z);
        this.sprites = sprites;
        this.shape = shape;
        this.velocityX = vx;
        this.velocityY = vy;
        this.velocityZ = vz;
        this.collidesWithWorld = false;
        this.gravityStrength = 0.0F;
        this.setColor(rgb[0], rgb[1], rgb[2]);
        switch (shape) {
            case "star" -> {
                this.maxAge = 10 + this.random.nextInt(6);
                this.scale = 0.22F + this.random.nextFloat() * 0.2F;
                this.velocityMultiplier = 0.8F;
            }
            case "slash" -> {
                this.maxAge = 7 + this.random.nextInt(4);
                this.scale = 0.35F + this.random.nextFloat() * 0.35F;
                this.velocityMultiplier = 0.85F;
                this.angle = this.random.nextFloat() * (float) Math.PI * 2.0F;
                this.prevAngle = this.angle;
            }
            default -> {
                this.maxAge = 14 + this.random.nextInt(8);
                this.scale = 0.10F + this.random.nextFloat() * 0.10F;
                this.velocityMultiplier = 0.9F;
            }
        }
        this.setSpriteForAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.dead) {
            this.setSpriteForAge(this.sprites);
            int left = this.maxAge - this.age;
            if (left < 4) {
                this.setAlpha(Math.max(0.0F, left / 4.0F));
            }
        }
    }

    @Override
    public float getSize(float tickDelta) {
        float life = (this.age + tickDelta) / this.maxAge;
        float s = this.scale * (1.0F - life * ("star".equals(this.shape) ? 0.3F : 0.6F));
        // квантуем размер до 1/16 блока: ступенчатая, "пиксельная" анимация
        return Math.max(0.03F, Math.round(s * 16.0F) / 16.0F);
    }

    @Override
    public int getBrightness(float tint) {
        return 0xF000F0;
    }

    @Override
    public ParticleTextureSheet getType() {
        return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
    }
}
