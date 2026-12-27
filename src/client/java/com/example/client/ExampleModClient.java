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
                    if (lids > 0) drawLids(g, w, h);
                    if (lids >= 1) stars(g, w, h);
                    if (outline && (lids == 0 || lids >= 1)) {
                        blockOutline(g, w, h, delta.getGameTimeDeltaPartialTick(true));
                    }
                    if (lids >= 1 && outline) crosshair(g);
                    if (lids >= 1) sense(g, w, h);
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
    private static void drawLids(GuiGraphicsExtractor g, int w, int h) {
        if (lids >= 1) {
            g.fill(0, 0, w, h, 0xFF000000);
            return;
        }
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
    private static void sense(GuiGraphicsExtractor g, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        for (net.minecraft.client.player.AbstractClientPlayer other : mc.level.players()) {
            if (other == mc.player || other.isInvisible() || other.isSpectator()) continue;
            float dist = mc.player.distanceTo(other);
            if (dist > 2f || !mc.player.hasLineOfSight(other)) continue;

            double dx = other.getX() - mc.player.getX();
            double dz = other.getZ() - mc.player.getZ();
            double rel = Math.toDegrees(Math.atan2(-dx, dz)) - mc.player.getYRot();
            rel = ((rel % 360) + 540) % 360 - 180;
            int side = Math.abs(rel) <= 45 ? 0 : Math.abs(rel) >= 135 ? 2 : rel > 0 ? 1 : 3;

            float strength = 1f - dist / 3f;
            for (int i = 0; i < 20; i++) {
                int c = ((int) (strength * 90 * (1 - i / 20f)) << 24) | 0xFFFFFF;
                int a = i * 3, b = a + 3;
                if (side == 0) g.fill(0, a, w, b, c);
                if (side == 2) g.fill(0, h - b, w, h - a, c);
                if (side == 1) g.fill(w - b, 0, w - a, h, c);
                if (side == 3) g.fill(a, 0, b, h, c);
            }

            if (dist > 1.2f) continue;
            int x = side == 1 ? w * 4 / 5 : side == 3 ? w / 5 : w / 2;
            int y = side == 2 ? h - 80 : h / 2 - 40;
            Identifier skin = other.getSkin().body().texturePath();
            part(g, skin, x - 8, y, 8, 8, 8, 8);
            part(g, skin, x - 8, y, 40, 8, 8, 8);
            part(g, skin, x - 8, y + 16, 20, 20, 8, 12);
            part(g, skin, x - 16, y + 16, 44, 20, 4, 12);
            part(g, skin, x + 8, y + 16, 36, 52, 4, 12);
            part(g, skin, x - 8, y + 40, 4, 20, 4, 12);
            part(g, skin, x, y + 40, 20, 52, 4, 12);
            g.centeredText(mc.font, other.getName().getString(), x, y - 12, 0xCCFFFFFF);
        }
    }

    // кусок скина, увеличенный в 2 раза и полупрозрачный
    private static void part(GuiGraphicsExtractor g, Identifier skin,
                             int x, int y, int u, int v, int pw, int ph) {
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, skin,
                x, y, u, v, pw * 2, ph * 2, pw, ph, 64, 64, 0x60FFFFFF);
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
