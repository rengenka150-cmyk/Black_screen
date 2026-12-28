package com.example.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class ExampleModClient implements ClientModInitializer {
    private static boolean black = false;
    private static float lids = 0;          // 0 = глаза открыты, 1 = закрыты
    private static long lastFrame = 0;

    private static final int[] STARS = {0xFF6688, 0x66AAFF, 0xFFDD66, 0xAA77FF, 0x66FFCC};
    private static final int[] TIMES = {80, 150, 250, 450, 800};
    private static final String[] TIME_NAMES = {"мгновенно", "быстро", "средне", "плавно", "медленно"};
    // настройки
    private static int closeSpeed = 1;
    private static int openSpeed = 1;
    private static boolean outline = true;
    private static int hue = 0;          // 0..359
    private static int sat = 0;          // 0..100
    private static int val = 100;        // 0..100
    private static int thickness = 2;

    @Override
    public void onInitializeClient() {
        load();

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("black_screen", "main"));
        KeyMapping eyes = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.black_screen.eyes", InputConstants.UNKNOWN.getValue(), category));
        KeyMapping menu = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.black_screen.menu", InputConstants.UNKNOWN.getValue(), category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (eyes.consumeClick()) black = !black;
            while (menu.consumeClick()) client.gui.setScreen(new Menu());
            if (client.level == null) {
                black = false;
                lids = 0;
            }
                        if (client.player != null && client.level != null && client.player.tickCount % 4 == 0) {
                var p = client.player;
                double yaw = Math.toRadians(p.getYRot());
                boolean edge = p.tickCount % 12 == 0;
                double forward = edge ? 1.0 : -0.8;
                double side = (Math.random() < 0.5 ? -1 : 1)
                        * (edge ? 1.3 : Math.random() * 0.6);
                double x = p.getX() - Math.sin(yaw) * forward - Math.cos(yaw) * side;
                double z = p.getZ() + Math.cos(yaw) * forward - Math.sin(yaw) * side;
                double y = p.getY() + 0.6 + Math.random();
                // для нот первое число задаёт цвет
                client.level.addParticle(net.minecraft.core.particles.ParticleTypes.NOTE,
                        x, y, z, Math.random(), 0, 0);
                        }
        });

        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR,
                old -> (graphics, delta) -> crosshair(graphics));

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("black_screen", "eyes"),
                (g, delta) -> {
                    int w = g.guiWidth();
                    int h = g.guiHeight();
                    animate();
                    if (lids == 0) mood(g, w, h);
                    if (lids > 0) drawLids(g, w, h);
                    if (lids >= 1) stars(g, w, h);
                    if (outline && (lids == 0 || lids >= 1)) {
                        blockOutline(g, w, h, delta.getGameTimeDeltaPartialTick(true));
                    }
                    if (lids >= 1 && outline) crosshair(g);
                });
    }

    private static void animate() {
        long now = System.currentTimeMillis();
        float passed = Math.min(now - lastFrame, 50);
        lastFrame = now;
        if (black && lids < 1) {
            lids = Math.min(1, lids + passed / TIMES[closeSpeed]);
        } else if (!black && lids > 0) {
            lids = Math.max(0, lids - passed / TIMES[openSpeed]);
        }
    }

    // изогнутые веки в форме глаза
        private static long fullAt = 0;
        private static void drawLids(GuiGraphicsExtractor g, int w, int h) {
        if (lids >= 1) {
            long now = System.currentTimeMillis();
            if (fullAt == 0) fullAt = now;
            float t = Math.max(0f, Math.min(1f, (now - fullAt - 200) / 800f));
            int alpha = (int) ((1 - t) * 255);
            if (alpha > 0) g.fill(0, 0, w, h, alpha << 24);
            return;
        }
        fullAt = 0;
        float p = lids * lids * (3 - 2 * lids);
        for (int x = 0; x < w; x += 2) {
            double u = (x - w / 2.0) / (w / 2.0);
            double open = (1 - p) * (h / 2.0) * (1 - 0.35 * u * u) / 0.65;
            int top = (int) (h / 2.0 - open);
            int bottom = h - top;
            if (top > 0) {
                g.fill(x, 0, x + 2, top, 0xFF000000);
                g.fill(x, bottom, x + 2, h, 0xFF000000);
            }
            for (int i = 0; i < 5; i++) {
                int c = (210 - i * 40) << 24;
                int y = top + i * 3;
                if (y >= 0 && y + 3 <= h / 2) {
                    g.fill(x, y, x + 2, y + 3, c);
                    g.fill(x, h - y - 3, x + 2, h - y, c);
                }
            }
        }
    }
    public static boolean isDark() {
        return black && lids >= 1;
    }
    private static float wet = 0, frost = 0, heat = 0;
    private static long lastBeat = 0;

    private static float ease(float now, boolean on) {
        return Math.max(0, Math.min(1, now + (on ? 0.01f : -0.004f)));
    }

    private static void edges(GuiGraphicsExtractor g, int w, int h, int rgb, float power) {
        int step = Math.max(1, h / 60);
        for (int i = 0; i < 14; i++) {
            int c = ((int) (power * 130 * (1 - i / 14f)) << 24) | rgb;
            int a = i * step, b = a + step;
            g.fill(a, a, w - a, b, c);
            g.fill(a, h - b, w - a, h - a, c);
            g.fill(a, b, b, h - b, c);
            g.fill(w - b, b, w - a, h - b, c);
        }
    }

    private static void mood(GuiGraphicsExtractor g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        var p = mc.player;
        float temp = mc.level.getBiome(p.blockPosition()).value().getBaseTemperature();
        wet = ease(wet, p.isInWaterOrRain() && !p.isUnderWater() && temp >= 0.15f);
        frost = ease(frost, temp < 0.15f);
        heat = ease(heat, temp >= 1.8f);
        double t = (System.currentTimeMillis() % 1000000) / 1000.0;

        if (frost > 0) {
            edges(g, w, h, 0xCCEEFF, frost);
            for (int i = 0; i < 120; i++) {
                int depth = (int) ((i * 0.754878 % 1) * h / 8);
                int x = (int) ((i * 0.618034 % 1) * w);
                int y = i % 2 == 0 ? depth : h - depth;
                int c = ((int) (frost * 150) << 24) | 0xFFFFFF;
                g.fill(x - 2, y, x + 3, y + 1, c);
                g.fill(x, y - 2, x + 1, y + 3, c);
            }
        }

        if (wet > 0) {
            for (int i = 0; i < 22; i++) {
                int x = (int) ((i * 0.618034 % 1) * w);
                int y = (int) (((t * (0.05 + i % 5 * 0.03) + i * 0.37) % 1) * h);
                g.fill(x, y - 10, x + 1, y, ((int) (wet * 50) << 24) | 0xAADDFF);
                g.fill(x - 1, y, x + 2, y + 4, ((int) (wet * 130) << 24) | 0xAADDFF);
            }
        }

        if (heat > 0) {
            edges(g, w, h, 0xFF8822, heat * 0.5f);
            for (int i = 0; i < 6; i++) {
                int y = h - (int) (((t * 0.08 + i / 6.0) % 1) * h / 2);
                int shift = (int) (Math.sin(t * 3 + i) * 12);
                g.fill(shift, y, w + shift, y + 2, ((int) (heat * 18) << 24) | 0xFFCC88);
            }
        }

        if (p.getHealth() <= 6 && p.getHealth() > 0 && !p.isCreative() && !p.isSpectator()) {
            long now = System.currentTimeMillis();
            if (now - lastBeat >= 900) {
                lastBeat = now;
                p.playSound(net.minecraft.sounds.SoundEvents.WARDEN_HEARTBEAT, 0.8f, 1f);
            }
            edges(g, w, h, 0xAA0000, 1f - (now - lastBeat) / 900f * 0.7f);
        }
    }
    private static void stars(GuiGraphicsExtractor g, int w, int h) {
        double t = (System.currentTimeMillis() % 1000000) / 1000.0;
        for (int i = 0; i < 40; i++) {
            int x = (int) ((i * 0.618034 % 1) * w + Math.sin(t * 0.3 + i) * 8);
            int y = (int) ((i * 0.754878 % 1) * h + Math.cos(t * 0.25 + i * 2) * 8);
            int alpha = (int) ((Math.sin(t * 1.3 + i * 1.7) + 1) * 45);
            int size = 1 + i % 2;
            g.fill(x, y, x + size, y + size, (alpha << 24) | STARS[i % STARS.length]);
        }
    }

    // обводка блока, на который смотришь (только от первого лица)
    private static void blockOutline(GuiGraphicsExtractor g, int w, int h, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !mc.options.getCameraType().isFirstPerson()) return;

        HitResult hit = mc.player.pick(mc.player.blockInteractionRange(), partial, false);
        if (hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = ((BlockHitResult) hit).getBlockPos();

        Vec3 eye = mc.player.getEyePosition(partial);
        Vec3 forward = mc.player.getViewVector(partial);
        double yaw = Math.toRadians(mc.player.getViewYRot(partial));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = right.cross(forward);
        int outlineColor = 0xFF000000 | hsv(hue, sat, val);
        double focal = (h / 2.0) / Math.tan(Math.toRadians(mc.options.fov().get()) / 2);

        mc.level.getBlockState(pos).getShape(mc.level, pos).forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            Vec3 a = new Vec3(pos.getX() + x1, pos.getY() + y1, pos.getZ() + z1).subtract(eye);
            Vec3 b = new Vec3(pos.getX() + x2, pos.getY() + y2, pos.getZ() + z2).subtract(eye);
            double za = a.dot(forward);
            double zb = b.dot(forward);
            double near = 0.05;
            if (za < near && zb < near) return;
            if (za < near) {
                a = a.add(b.subtract(a).scale((near - za) / (zb - za)));
                za = near;
            } else if (zb < near) {
                b = b.add(a.subtract(b).scale((near - zb) / (za - zb)));
                zb = near;
            }
            line(g, outlineColor,
                    w / 2.0 + a.dot(right) / za * focal, h / 2.0 - a.dot(up) / za * focal,
                    w / 2.0 + b.dot(right) / zb * focal, h / 2.0 - b.dot(up) / zb * focal);
        });
    }

    private static void line(GuiGraphicsExtractor g, int color, double x1, double y1, double x2, double y2) {
        int steps = (int) Math.min(1500, Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1))) + 1;
        for (int i = 0; i <= steps; i++) {
            int x = (int) (x1 + (x2 - x1) * i / steps);
            int y = (int) (y1 + (y2 - y1) * i / steps);
            if (x < 0 || y < 0 || x >= g.guiWidth() || y >= g.guiHeight()) continue;
            g.fill(x, y, x + thickness, y + thickness, color);
        }
    }

    private static void crosshair(GuiGraphicsExtractor g) {
        if (Minecraft.getInstance().options.getCameraType() == CameraType.THIRD_PERSON_FRONT) return;
        int x = g.guiWidth() / 2;
        int y = g.guiHeight() / 2;
        int c = 0xFFFFFFFF;
        int l = x - 7, r = x + 8;
        int t = y - 7, b = y + 8;
        g.fill(l, t, l + 4, t + 1, c);
        g.fill(l, t, l + 1, t + 4, c);
        g.fill(r - 4, t, r, t + 1, c);
        g.fill(r - 1, t, r, t + 4, c);
        g.fill(l, b - 1, l + 4, b, c);
        g.fill(l, b - 4, l + 1, b, c);
        g.fill(r - 4, b - 1, r, b, c);
        g.fill(r - 1, b - 4, r, b, c);
        g.fill(x - 2, y, x + 3, y + 1, c);
        g.fill(x, y - 2, x + 1, y + 3, c);
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("black_screen.properties");
    }

    private static int read(Properties p, String name, int def, int min, int max) {
        try {
            int v = Integer.parseInt(p.getProperty(name, "" + def));
            return Math.max(min, Math.min(max, v));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static void load() {
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(file())) {
            p.load(in);
        } catch (Exception e) {
            return;
        }
        closeSpeed = read(p, "close", 1, 0, TIMES.length - 1);
        openSpeed = read(p, "open", 1, 0, TIMES.length - 1);
        outline = read(p, "outline", 1, 0, 1) == 1;
        hue = read(p, "hue", 0, 0, 359);
        sat = read(p, "sat", 0, 0, 100);
        val = read(p, "val", 100, 0, 100);
        thickness = read(p, "thickness", 2, 1, 4);
    }

    private static void save() {
        Properties p = new Properties();
        p.setProperty("close", "" + closeSpeed);
        p.setProperty("open", "" + openSpeed);
        p.setProperty("outline", outline ? "1" : "0");
        p.setProperty("hue", "" + hue);
        p.setProperty("sat", "" + sat);
        p.setProperty("val", "" + val);
        p.setProperty("thickness", "" + thickness);
        try (Writer out = Files.newBufferedWriter(file())) {
            p.store(out, "Black Screen");
        } catch (Exception e) {
            System.out.println("Black Screen: не удалось сохранить настройки: " + e);
        }
    }

    private static int hsv(int h, int s, int v) {
        float sf = s / 100f, vf = v / 100f;
        int r = channel(5, h, sf, vf), g = channel(3, h, sf, vf), b = channel(1, h, sf, vf);
        return (r << 16) | (g << 8) | b;
    }

    private static int channel(int n, int h, float s, float v) {
        float k = (n + h / 60f) % 6;
        return Math.round((v - v * s * Math.max(0, Math.min(Math.min(k, 4 - k), 1))) * 255);
    }

    // меню в стиле инвентаря
    private static class Menu extends Screen {
        private static final int PW = 200, PH = 140, ROW = 22;
        private static final String[] NAMES = {"Закрывание", "Открывание", "Обводка", "Цвет", "Толщина"};
        private int shelf = -1;      // какая полка открыта
        private int drag = 0;        // 1 = квадрат цвета, 2 = ползунок

        Menu() {
            super(Component.literal("Black Screen"));
        }

        private int left() { return (width - PW) / 2; }
        private int top() { return (height - PH) / 2; }

        private String[] options(int row) {
            if (row == 0 || row == 1) return TIME_NAMES;
            if (row == 2) return new String[]{"выкл", "вкл"};
            return new String[]{"1", "2", "3", "4"};
        }

        private int selected(int row) {
            if (row == 0) return closeSpeed;
            if (row == 1) return openSpeed;
            if (row == 2) return outline ? 1 : 0;
            return thickness - 1;
        }

        private int shelfY(int row) {
            int size = options(row).length * 16 + 4;
            return Math.max(0, Math.min(top() + 20 + row * ROW + 20, height - size));
        }

        private void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
            g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000);
            g.fill(x, y, x + w, y + h, 0xFFFFFFFF);
            g.fill(x + 2, y + 2, x + w, y + h, 0xFF555555);
            g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xFFC6C6C6);
        }

        private void slot(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active) {
            g.fill(x, y, x + w, y + h, 0xFFFFFFFF);
            g.fill(x, y, x + w - 1, y + h - 1, 0xFF373737);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, active ? 0xFFB0B0FF : 0xFF8B8B8B);
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            super.extractRenderState(g, mouseX, mouseY, a);
            int x = left(), y = top();
            panel(g, x, y, PW, PH);
            g.text(font, "Black Screen", x + 8, y + 7, 0xFF404040, false);

            for (int row = 0; row < NAMES.length; row++) {
                int ry = y + 20 + row * ROW;
                slot(g, x + 8, ry, PW - 16, 20, shelf == row);
                g.text(font, NAMES[row], x + 14, ry + 6, 0xFFFFFFFF, true);
                if (row == 3) {
                    g.fill(x + PW - 34, ry + 3, x + PW - 12, ry + 17, 0xFF000000 | hsv(hue, sat, val));
                } else {
                    String value = options(row)[selected(row)];
                    g.text(font, value, x + PW - 14 - font.width(value), ry + 6, 0xFFFFFF55, true);
                }
            }

            if (shelf == 3) {
                colorPicker(g);
            } else if (shelf >= 0) {
                String[] opts = options(shelf);
                int sx = x + PW - 90, sy = shelfY(shelf);
                panel(g, sx, sy, 86, opts.length * 16 + 4);
                for (int i = 0; i < opts.length; i++) {
                    slot(g, sx + 3, sy + 3 + i * 16, 80, 15, i == selected(shelf));
                    g.centeredText(font, opts[i], sx + 43, sy + 6 + i * 16, 0xFFFFFFFF);
                }
            }
        }

        private void colorPicker(GuiGraphicsExtractor g) {
            int px = width / 2 - 75, py = height / 2 - 65;
            panel(g, px, py, 150, 130);
            int qx = px + 8, qy = py + 8;
            for (int i = 0; i < 50; i++) {
                for (int j = 0; j < 50; j++) {
                    int c = 0xFF000000 | hsv(hue, i * 100 / 49, 100 - j * 100 / 49);
                    g.fill(qx + i * 2, qy + j * 2, qx + i * 2 + 2, qy + j * 2 + 2, c);
                }
            }
            int bx = px + 118;
            for (int j = 0; j < 100; j++) {
                g.fill(bx, qy + j, bx + 20, qy + j + 1, 0xFF000000 | hsv(j * 359 / 99, 100, 100));
            }
            int cx = qx + sat, cy = qy + 100 - val;
            g.fill(cx - 3, cy - 3, cx + 3, cy + 3, 0xFF000000);
            g.fill(cx - 2, cy - 2, cx + 2, cy + 2, 0xFFFFFFFF);
            int hy = qy + hue * 99 / 359;
            g.fill(bx - 2, hy - 1, bx + 22, hy + 1, 0xFFFFFFFF);
            slot(g, px + 45, py + 112, 60, 14, false);
            g.centeredText(font, "Готово", px + 75, py + 115, 0xFFFFFFFF);
        }

        private static boolean inside(double mx, double my, int x, int y, int w, int h) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }

        private void pickColor(double mx, double my) {
            int qx = width / 2 - 67, qy = height / 2 - 57;
            if (drag == 1) {
                sat = (int) Math.max(0, Math.min(100, mx - qx));
                val = 100 - (int) Math.max(0, Math.min(100, my - qy));
            } else if (drag == 2) {
                hue = (int) (Math.max(0, Math.min(99, my - qy)) * 359 / 99);
            }
            save();
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            double mx = event.x(), my = event.y();
            drag = 0;
            if (shelf == 3) {
                int px = width / 2 - 75, py = height / 2 - 65;
                if (inside(mx, my, px + 8, py + 8, 100, 100)) drag = 1;
                else if (inside(mx, my, px + 116, py + 8, 24, 100)) drag = 2;
                else if (inside(mx, my, px + 45, py + 112, 60, 14) || !inside(mx, my, px, py, 150, 130)) shelf = -1;
                if (drag > 0) pickColor(mx, my);
                return true;
            }
            if (shelf >= 0) {
                int sx = left() + PW - 90, sy = shelfY(shelf);
                for (int i = 0; i < options(shelf).length; i++) {
                    if (inside(mx, my, sx + 3, sy + 3 + i * 16, 80, 15)) {
                        if (shelf == 0) closeSpeed = i;
                        else if (shelf == 1) openSpeed = i;
                        else if (shelf == 2) outline = i == 1;
                        else thickness = i + 1;
                        save();
                    }
                }
                shelf = -1;
                return true;
            }
            for (int row = 0; row < NAMES.length; row++) {
                if (inside(mx, my, left() + 8, top() + 20 + row * ROW, PW - 16, 20)) {
                    shelf = row;
                    return true;
                }
            }
            return super.mouseClicked(event, doubleClick);
        }

        @Override
        public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
            if (shelf == 3 && drag > 0) {
                pickColor(event.x(), event.y());
                return true;
            }
            return super.mouseDragged(event, dragX, dragY);
        }
    }
}
