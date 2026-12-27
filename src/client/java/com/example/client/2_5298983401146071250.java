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
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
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
import java.util.function.Supplier;

public class ExampleModClient implements ClientModInitializer {
    private static boolean black = false;
    private static float lids = 0;          // 0 = глаза открыты, 1 = закрыты
    private static long lastFrame = 0;
    private static long openedAt = 0;

    private static final int[] STARS = {0xFF6688, 0x66AAFF, 0xFFDD66, 0xAA77FF, 0x66FFCC};
    private static final int[] TIMES = {80, 150, 250, 450, 800};
    private static final String[] TIME_NAMES = {"мгновенно", "быстро", "средне", "плавно", "медленно"};
    private static final int[] COLORS = {0xFFFFFFFF, 0xFFFFFF55, 0xFF55FF55, 0xFF55FFFF, 0xFFFF77CC, 0xFFFF5555};
    private static final String[] COLOR_NAMES = {"белый", "жёлтый", "зелёный", "голубой", "розовый", "красный"};

    // настройки
    private static int closeSpeed = 1;
    private static int openSpeed = 1;
    private static boolean outline = true;
    private static int color = 0;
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
                openedAt = 0;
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
                    if (lids > 0) {
                        drawLids(g, w, h);
                        if (lids >= 1) {
                            stars(g, w, h);
                            if (outline) {
                                blockOutline(g, w, h, delta.getGameTimeDeltaPartialTick(true));
                                crosshair(g);
                            }
                        }
                    } else {
                        wakeUp(g, w, h);
                    }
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
            if (lids == 0) openedAt = now;
        }
    }

    private static void drawLids(GuiGraphicsExtractor g, int w, int h) {
        int lid = (int) Math.ceil(h * lids / 2);
        g.fill(0, 0, w, lid, 0xFF000000);
        g.fill(0, h - lid, w, h, 0xFF000000);
        if (lids < 1) {
            // мягкий край век
            for (int i = 0; i < 4; i++) {
                int c = (200 - i * 50) << 24;
                g.fill(0, lid + i * 2, w, lid + i * 2 + 2, c);
                g.fill(0, h - lid - i * 2 - 2, w, h - lid - i * 2, c);
            }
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

    // короткое затемнение по краям после открытия
    private static void wakeUp(GuiGraphicsExtractor g, int w, int h) {
        long passed = System.currentTimeMillis() - openedAt;
        if (passed >= 900) return;
        float fade = 1f - passed / 900f;
        int step = Math.max(1, h / 60);
        for (int i = 0; i < 14; i++) {
            int c = (int) (fade * 230 * (1 - i / 14f)) << 24;
            int a = i * step;
            int b = a + step;
            g.fill(a, a, w - a, b, c);
            g.fill(a, h - b, w - a, h - a, c);
            g.fill(a, b, b, h - b, c);
            g.fill(w - b, b, w - a, h - b, c);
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
            line(g,
                    w / 2.0 + a.dot(right) / za * focal, h / 2.0 - a.dot(up) / za * focal,
                    w / 2.0 + b.dot(right) / zb * focal, h / 2.0 - b.dot(up) / zb * focal);
        });
    }

    private static void line(GuiGraphicsExtractor g, double x1, double y1, double x2, double y2) {
        int steps = (int) Math.min(1500, Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1))) + 1;
        for (int i = 0; i <= steps; i++) {
            int x = (int) (x1 + (x2 - x1) * i / steps);
            int y = (int) (y1 + (y2 - y1) * i / steps);
            if (x < 0 || y < 0 || x >= g.guiWidth() || y >= g.guiHeight()) continue;
            g.fill(x, y, x + thickness, y + thickness, COLORS[color]);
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
        color = read(p, "color", 0, 0, COLORS.length - 1);
        thickness = read(p, "thickness", 2, 1, 4);
    }

    private static void save() {
        Properties p = new Properties();
        p.setProperty("close", "" + closeSpeed);
        p.setProperty("open", "" + openSpeed);
        p.setProperty("outline", outline ? "1" : "0");
        p.setProperty("color", "" + color);
        p.setProperty("thickness", "" + thickness);
        try (Writer out = Files.newBufferedWriter(file())) {
            p.store(out, "Black Screen");
        } catch (Exception e) {
            System.out.println("Black Screen: не удалось сохранить настройки: " + e);
        }
    }

    private static class Menu extends Screen {
        Menu() {
            super(Component.literal("Black Screen"));
        }

        @Override
        protected void init() {
            option(0, () -> "Закрывание: " + TIME_NAMES[closeSpeed],
                    () -> closeSpeed = (closeSpeed + 1) % TIMES.length);
            option(1, () -> "Открывание: " + TIME_NAMES[openSpeed],
                    () -> openSpeed = (openSpeed + 1) % TIMES.length);
            option(2, () -> "Обводка в темноте: " + (outline ? "вкл" : "выкл"),
                    () -> outline = !outline);
            option(3, () -> "Цвет обводки: " + COLOR_NAMES[color],
                    () -> color = (color + 1) % COLORS.length);
            option(4, () -> "Толщина обводки: " + thickness,
                    () -> thickness = thickness % 4 + 1);
            addRenderableWidget(Button.builder(Component.literal("Готово"), button -> onClose())
                    .bounds(width / 2 - 100, height / 2 + 62, 200, 20).build());
        }

        private void option(int row, Supplier<String> label, Runnable change) {
            addRenderableWidget(Button.builder(Component.literal(label.get()), button -> {
                change.run();
                save();
                button.setMessage(Component.literal(label.get()));
            }).bounds(width / 2 - 100, height / 2 - 70 + row * 24, 200, 20).build());
        }
    }
}
