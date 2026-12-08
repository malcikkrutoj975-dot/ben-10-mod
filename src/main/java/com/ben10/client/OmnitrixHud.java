package com.ben10.client;

import com.ben10.Alien;
import com.ben10.Ben10Mod;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** HUD Омнитрикса в пиксельном аниме-стиле: циферблат, колесо выбора, карточки способностей, баннер, вспышка. */
public final class OmnitrixHud {
    private static final Identifier DIAL = Ben10Mod.id("textures/gui/omnitrix_dial.png");
    private static long lastFrame = 0L;

    private OmnitrixHud() {
    }

    private static int argb(int alpha, int rgb) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }

    private static float hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0xFFFF) / 65535.0F;
    }

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) {
            return;
        }
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0L ? 0.016F : Math.min(0.1F, (now - lastFrame) / 1000.0F);
        lastFrame = now;
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        TextRenderer tr = mc.textRenderer;

        Alien selected = Alien.byIndex(ClientAlienState.selected);
        Alien active = Alien.byIndex(ClientAlienState.active);

        if (active != null && ClientAlienState.ticksLeft < 200) {
            drawLowTime(ctx, tr, w, h, now);
        }
        if ((ClientAlienState.hasOmnitrix || active != null) && (active != null || selected != null)) {
            drawMainPanel(ctx, tr, h, now, active != null ? active : selected, active);
            if (active == null) {
                drawWheel(ctx, tr, w, h, now, dt);
            }
        }
        drawFlash(ctx, w, h, now);
        drawBanner(ctx, tr, w, h, now);
    }

    // ------------------------------------------------------------------ pixel widgets
    private static void panel(DrawContext ctx, int x, int y, int w, int h, int accent) {
        int bg = 0xD00A110A;
        ctx.fill(x + 2, y, x + w - 2, y + h, bg);
        ctx.fill(x, y + 2, x + w, y + h - 2, bg);
        int c = argb(255, accent);
        ctx.fill(x + 2, y, x + w - 2, y + 1, c);
        ctx.fill(x + 2, y + h - 1, x + w - 2, y + h, c);
        ctx.fill(x, y + 2, x + 1, y + h - 2, c);
        ctx.fill(x + w - 1, y + 2, x + w, y + h - 2, c);
        ctx.fill(x + 1, y + 1, x + 2, y + 2, c);
        ctx.fill(x + w - 2, y + 1, x + w - 1, y + 2, c);
        ctx.fill(x + 1, y + h - 2, x + 2, y + h - 1, c);
        ctx.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, c);
        for (int yy = y + 3; yy < y + h - 3; yy += 3) {
            ctx.fill(x + 2, yy, x + w - 2, yy + 1, 0x16FFFFFF);
        }
    }

    private static void scaledText(DrawContext ctx, TextRenderer tr, Text text, float x, float y, float scale, int color) {
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(x, y, 0.0F);
        m.scale(scale, scale, 1.0F);
        ctx.drawTextWithShadow(tr, text, 0, 0, color);
        m.pop();
    }

    private static void segmentBar(DrawContext ctx, int x, int y, int blocks, int bw, int bh, float frac, int color) {
        int lit = Math.round(Math.max(0.0F, Math.min(1.0F, frac)) * blocks);
        for (int i = 0; i < blocks; i++) {
            int bx = x + i * (bw + 1);
            ctx.fill(bx, y, bx + bw, y + bh, i < lit ? argb(255, color) : 0xFF1A241A);
            if (i < lit) {
                ctx.fill(bx, y, bx + bw, y + 1, 0x55FFFFFF);
            }
        }
    }

    private static void radialTick(DrawContext ctx, int cx, int cy, float angleDeg, int r0, int r1, int thick, int color) {
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(cx, cy, 0.0F);
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(angleDeg));
        ctx.fill(r0, -thick / 2, r1, -thick / 2 + thick, color);
        m.pop();
    }

    // ------------------------------------------------------------------ main panel
    private static void drawMainPanel(DrawContext ctx, TextRenderer tr, int h, long now, Alien shown, Alien active) {
        int x = 10;
        int y = h - 100;
        panel(ctx, x, y, 214, 90, shown.color);

        int cx = x + 46;
        int cy = y + 45;

        float frac;
        int ringColor;
        Text status;
        if (active != null) {
            frac = ClientAlienState.ticksLeft / (float) active.durationTicks;
            boolean warn = ClientAlienState.ticksLeft < 200;
            ringColor = warn ? (now / 200 % 2 == 0 ? 0xFF3030 : 0xFF8040) : 0x40FF60;
            status = Text.translatable("hud.ben10.time", (ClientAlienState.ticksLeft + 19) / 20);
        } else if (ClientAlienState.cooldown > 0) {
            frac = 1.0F - Math.min(1.0F, ClientAlienState.cooldown / 400.0F);
            ringColor = 0xFF9020;
            status = Text.translatable("hud.ben10.recharge", (ClientAlienState.cooldown + 19) / 20);
        } else {
            frac = 1.0F;
            float pulse = 0.65F + 0.35F * MathHelper.sin(now / 250.0F);
            ringColor = ((int) (0x40 * pulse) << 16) | ((int) (0xFF * pulse) << 8) | (int) (0x60 * pulse);
            status = Text.translatable("hud.ben10.ready", Ben10Client.TRANSFORM.getBoundKeyLocalizedText());
        }

        // сегментированное кольцо вокруг циферблата
        int n = 40;
        int lit = Math.round(frac * n);
        for (int i = 0; i < n; i++) {
            radialTick(ctx, cx, cy, -90.0F + i * 360.0F / n, 33, 40, 3, i < lit ? argb(255, ringColor) : 0xFF16221A);
        }

        // вращающийся циферблат + иконка
        MatrixStack m = ctx.getMatrices();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        float rr = ((ringColor >> 16) & 255) / 255.0F, gg = ((ringColor >> 8) & 255) / 255.0F, bb = (ringColor & 255) / 255.0F;
        m.push();
        m.translate(cx, cy, 0.0F);
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((now % 16000L) / 16000.0F * 360.0F));
        RenderSystem.setShaderColor(rr, gg, bb, 0.9F);
        ctx.drawTexture(DIAL, -29, -29, 58, 58, 0.0F, 0.0F, 64, 64, 64, 64);
        m.pop();
        boolean dim = active == null && ClientAlienState.cooldown > 0;
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, dim ? 0.45F : 1.0F);
        int isz = 36 + (int) Math.round(2.0 * MathHelper.sin(now / 300.0F));
        ctx.drawTexture(shown.icon(), cx - isz / 2, cy - isz / 2, isz, isz, 0.0F, 0.0F, 64, 64, 64, 64);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();

        // имя, статус, полоса
        int tx = x + 94;
        scaledText(ctx, tr, shown.displayName(), tx, y + 6, 1.3F, 0xFF000000 | shown.color);
        ctx.drawTextWithShadow(tr, status, tx, y + 21, 0xFFFFFFFF);
        segmentBar(ctx, tx, y + 33, 15, 6, 4, frac, ringColor);

        // карточки способностей
        drawAbility(ctx, tr, tx, y + 44, Ben10Client.ABILITY1.getBoundKeyLocalizedText(), shown.abilityName(0),
                active != null ? ClientAlienState.ability1 : 0, shown.cooldown1, shown.color, active != null);
        drawAbility(ctx, tr, tx, y + 66, Ben10Client.ABILITY2.getBoundKeyLocalizedText(), shown.abilityName(1),
                active != null ? ClientAlienState.ability2 : 0, shown.cooldown2, shown.color, active != null);
    }

    private static void drawAbility(DrawContext ctx, TextRenderer tr, int x, int y, Text key, Text name,
                                    int cd, int maxCd, int color, boolean enabled) {
        boolean ready = cd <= 0;
        int accent = enabled ? color : 0x556655;
        ctx.fill(x, y, x + 18, y + 18, 0xFF0E160E);
        ctx.fill(x, y, x + 18, y + 1, argb(255, accent));
        ctx.fill(x, y + 17, x + 18, y + 18, argb(255, accent));
        ctx.fill(x, y, x + 1, y + 18, argb(255, accent));
        ctx.fill(x + 17, y, x + 18, y + 18, argb(255, accent));
        String k = key.getString();
        if (k.length() > 2) {
            k = k.substring(0, 2);
        }
        ctx.drawCenteredTextWithShadow(tr, Text.literal(k), x + 9, y + 5, ready && enabled ? 0xFFFFFFFF : 0xFF888888);
        ctx.drawTextWithShadow(tr, name, x + 22, y + 1, ready && enabled ? 0xFFFFFFFF : 0xFF8A8A8A);
        float f = enabled && maxCd > 0 ? 1.0F - Math.min(1.0F, cd / (float) maxCd) : 0.0F;
        segmentBar(ctx, x + 22, y + 12, 12, 6, 3, enabled ? f : 0.0F, color);
    }

    // ------------------------------------------------------------------ wheel
    private static void drawWheel(DrawContext ctx, TextRenderer tr, int w, int h, long now, float dt) {
        long since = now - ClientAlienState.selectShownAt;
        if (since > 2600L || since < 0L) {
            return;
        }
        float fade = since < 180L ? since / 180.0F : since > 2200L ? (2600L - since) / 400.0F : 1.0F;
        Alien[] all = Alien.values();
        int count = all.length;
        float step = 360.0F / count;

        float target = -ClientAlienState.selected * step;
        float diff = MathHelper.wrapDegrees(target - ClientAlienState.wheelAngle);
        ClientAlienState.wheelAngle += diff * Math.min(1.0F, dt * 12.0F);

        Alien sel = Alien.byIndex(ClientAlienState.selected);
        int cx = w / 2;
        int cy = h / 2 + 30;
        int radius = 78;
        int col = sel == null ? 0x40FF60 : sel.color;

        // подложка: тёмный пиксельный диск и кольцо делений
        for (int i = 0; i < 72; i++) {
            radialTick(ctx, cx, cy, i * 5.0F, radius - 34, radius - 30, 2, argb((int) (90 * fade), 0x40FF60));
        }
        for (int i = 0; i < 36; i++) {
            radialTick(ctx, cx, cy, i * 10.0F + now / 40.0F, radius + 30, radius + 36, 2, argb((int) (160 * fade), col));
        }
        int bgA = (int) (150 * fade);
        ctx.fill(cx - 44, cy - 30, cx + 44, cy + 30, argb(bgA, 0x050A05));
        ctx.fill(cx - 46, cy - 28, cx + 46, cy + 28, argb(bgA, 0x050A05));

        MatrixStack m = ctx.getMatrices();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        m.push();
        m.translate(cx, cy, 0.0F);
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((now % 8000L) / 8000.0F * 360.0F));
        RenderSystem.setShaderColor(0.25F, 1.0F, 0.4F, 0.35F * fade);
        ctx.drawTexture(DIAL, -50, -50, 100, 100, 0.0F, 0.0F, 64, 64, 64, 64);
        m.pop();

        // иконки по кругу; выбранная сверху и крупнее
        int selIdx = ClientAlienState.selected;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < count; i++) {
                boolean isSel = i == selIdx;
                if ((pass == 1) != isSel) {
                    continue;
                }
                float ang = -90.0F + i * step + ClientAlienState.wheelAngle;
                float d = Math.abs(MathHelper.wrapDegrees(ang + 90.0F)) / 180.0F;
                float near = 1.0F - d;
                int size = (int) (22 + 26 * near * near * near);
                float px = cx + radius * MathHelper.cos(ang * (float) Math.PI / 180.0F);
                float py = cy + radius * MathHelper.sin(ang * (float) Math.PI / 180.0F);
                int ix = (int) px - size / 2;
                int iy = (int) py - size / 2;
                if (isSel) {
                    int a = argb((int) (130 * fade), all[i].color);
                    ctx.fill(ix - 4, iy - 4, ix + size + 4, iy + size + 4, a);
                    int bc = argb((int) (255 * fade), all[i].color);
                    ctx.fill(ix - 4, iy - 4, ix + size + 4, iy - 3, bc);
                    ctx.fill(ix - 4, iy + size + 3, ix + size + 4, iy + size + 4, bc);
                    ctx.fill(ix - 4, iy - 4, ix - 3, iy + size + 4, bc);
                    ctx.fill(ix + size + 3, iy - 4, ix + size + 4, iy + size + 4, bc);
                }
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, (0.35F + 0.65F * near) * fade);
                ctx.drawTexture(all[i].icon(), ix, iy, size, size, 0.0F, 0.0F, 64, 64, 64, 64);
            }
        }
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();

        if (sel != null) {
            int ta = Math.max(8, (int) (255 * fade));
            ctx.drawCenteredTextWithShadow(tr, sel.displayName(), cx, cy - 20, (ta << 24) | sel.color);
            ctx.drawCenteredTextWithShadow(tr, sel.abilityName(0), cx, cy - 4, (ta << 24) | 0xDDDDDD);
            ctx.drawCenteredTextWithShadow(tr, sel.abilityName(1), cx, cy + 6, (ta << 24) | 0xDDDDDD);
            ctx.drawCenteredTextWithShadow(tr, Text.translatable("hud.ben10.wheel_hint"), cx, cy + 20, (Math.max(8, ta / 2) << 24) | 0x88AA88);
        }
    }

    // ------------------------------------------------------------------ anime transform effects
    private static void drawFlash(DrawContext ctx, int w, int h, long now) {
        float f = ClientAlienState.flash;
        if (f <= 0.01F) {
            return;
        }
        // 1) белый «импакт-фрейм»
        if (f > 0.8F) {
            ctx.fill(0, 0, w, h, argb((int) ((f - 0.8F) * 5.0F * 230), 0xEFFFEF));
        }
        // 2) скоростные линии из центра
        if (f > 0.3F) {
            int cx = w / 2, cy = h / 2;
            int far = (int) Math.hypot(w, h);
            for (int i = 0; i < 44; i++) {
                float hs = hash(i, 7);
                float ang = i * (360.0F / 44.0F) + hs * 6.0F;
                int r0 = (int) (50 + hs * 140 + (1.0F - f) * 160);
                int thick = 1 + (i % 3);
                int c = i % 2 == 0 ? 0xFFFFFF : 0x60FF80;
                radialTick(ctx, cx, cy, ang, r0, far, thick, argb((int) (Math.min(1.0F, f * 1.3F) * 200), c));
            }
        }
        // 3) пиксельное растворение
        int cell = 16;
        int cw = w / cell + 1, ch = h / cell + 1;
        for (int gy = 0; gy < ch; gy++) {
            for (int gx = 0; gx < cw; gx++) {
                float nz = hash(gx, gy);
                float dx = (gx * cell - w / 2.0F) / (w / 2.0F);
                float dy = (gy * cell - h / 2.0F) / (h / 2.0F);
                float dist = Math.min(1.0F, (float) Math.sqrt(dx * dx + dy * dy) / 1.4F);
                float v = f * 1.15F - (1.0F - dist) * 0.3F;
                if (nz < v) {
                    int col = nz < 0.12F ? 0xFFFFFF : nz < 0.5F ? ClientAlienState.flashColor : 0x1CA83C;
                    ctx.fill(gx * cell, gy * cell, gx * cell + cell, gy * cell + cell, argb((int) (Math.min(1.0F, v - nz + 0.2F) * 150), col));
                }
            }
        }
    }

    private static void drawBanner(DrawContext ctx, TextRenderer tr, int w, int h, long now) {
        Alien a = Alien.byIndex(ClientAlienState.bannerAlien);
        if (a == null) {
            return;
        }
        long t = now - ClientAlienState.bannerStart;
        if (t < 0L || t > 1700L) {
            return;
        }
        float slide = t < 220L ? 1.0F - t / 220.0F : 0.0F;
        slide = slide * slide;
        float fade = t > 1350L ? (1700L - t) / 350.0F : 1.0F;
        int y = (int) (h * 0.22F);
        int off = (int) (-slide * w);
        int a8 = (int) (255 * fade);

        ctx.fill(off, y - 6, off + w, y + 40, argb((int) (150 * fade), 0x04080A));
        ctx.fill(off, y - 8, off + w, y - 6, argb(a8, a.color));
        ctx.fill(off, y + 40, off + w, y + 42, argb(a8, a.color));
        // пиксельная «зубчатая» кромка
        for (int i = 0; i < w; i += 8) {
            ctx.fill(off + i, y - 10, off + i + 4, y - 8, argb((int) (a8 * 0.7F), a.color));
            ctx.fill(off + i + 4, y + 42, off + i + 8, y + 44, argb((int) (a8 * 0.7F), a.color));
        }
        Text name = a.displayName();
        float scale = 3.0F;
        float tw = tr.getWidth(name) * scale;
        float tx = (w - tw) / 2.0F + off;
        scaledText(ctx, tr, name, tx + 2, y + 6 + 2, scale, argb(a8, 0x000000));
        scaledText(ctx, tr, name, tx, y + 6, scale, (a8 << 24) | a.color);
    }

    private static void drawLowTime(DrawContext ctx, TextRenderer tr, int w, int h, long now) {
        float blink = (now / 220 % 2 == 0) ? 1.0F : 0.45F;
        int c = argb((int) (130 * blink), 0xFF2020);
        int t = 6;
        ctx.fill(0, 0, w, t, c);
        ctx.fill(0, h - t, w, h, c);
        ctx.fill(0, t, t, h - t, c);
        ctx.fill(w - t, t, w, h - t, c);
        ctx.fill(t, t, t * 2, t * 2, c);
        ctx.fill(w - t * 2, t, w - t, t * 2, c);
        ctx.fill(t, h - t * 2, t * 2, h - t, c);
        ctx.fill(w - t * 2, h - t * 2, w - t, h - t, c);
        if (blink > 0.9F) {
            ctx.drawCenteredTextWithShadow(tr, Text.translatable("hud.ben10.warning"), w / 2, 22, 0xFFFF4040);
        }
    }
}
