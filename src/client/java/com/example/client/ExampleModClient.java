package com.example.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public class ExampleModClient implements ClientModInitializer {
    private static boolean black = false;
    private static long openedAt = 0;
    private static final int[] COLORS = {0xFF6688, 0x66AAFF, 0xFFDD66, 0xAA77FF, 0x66FFCC};

    @Override
    public void onInitializeClient() {
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "Чёрный экран",
                InputConstants.UNKNOWN.getValue(),
                KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.consumeClick()) {
                black = !black;
                if (!black) openedAt = System.currentTimeMillis();
            }
            if (client.level == null) {
                black = false;
                openedAt = 0;
            }
        });

        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR,
                old -> (graphics, delta) -> crosshair(graphics));

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath("black_screen", "eyes"),
                (graphics, delta) -> {
                    int w = graphics.guiWidth();
                    int h = graphics.guiHeight();
                    if (black) {
                        graphics.fill(0, 0, w, h, 0xFF000000);
                        stars(graphics, w, h);
                    } else {
                        wakeUp(graphics, w, h);
                    }
                });
    }

    private static void stars(GuiGraphicsExtractor g, int w, int h) {
        double t = (System.currentTimeMillis() % 1000000) / 1000.0;
        for (int i = 0; i < 40; i++) {
            int x = (int) ((i * 0.618034 % 1) * w + Math.sin(t * 0.3 + i) * 8);
            int y = (int) ((i * 0.754878 % 1) * h + Math.cos(t * 0.25 + i * 2) * 8);
            int alpha = (int) ((Math.sin(t * 1.3 + i * 1.7) + 1) * 45);
            int size = 1 + i % 2;
            g.fill(x, y, x + size, y + size, (alpha << 24) | COLORS[i % COLORS.length]);
        }
    }

    private static void wakeUp(GuiGraphicsExtractor g, int w, int h) {
        long passed = System.currentTimeMillis() - openedAt;
        if (passed >= 2500) return;
        float fade = 1f - passed / 2500f;

        g.fill(0, 0, w, h, (int) (fade * fade * 180) << 24);

        int step = Math.max(1, h / 60);
        for (int i = 0; i < 20; i++) {
            int color = (int) (fade * 200 * (1 - i / 20f)) << 24;
            int a = i * step;
            int b = a + step;
            g.fill(a, a, w - a, b, color);
            g.fill(a, h - b, w - a, h - a, color);
            g.fill(a, b, b, h - b, color);
            g.fill(w - b, b, w - a, h - b, color);
        }
    }
        private static void crosshair(GuiGraphicsExtractor g) {
        if (Minecraft.getInstance().options.getCameraType() == CameraType.THIRD_PERSON_FRONT) return;
        int x = g.guiWidth() / 2;
        int y = g.guiHeight() / 2;
        int c = 0xFFFFFFFF;

        int l = x - 7, r = x + 8;
        int t = y - 7, b = y + 8;

        // левый верхний уголок
        g.fill(l, t, l + 4, t + 1, c);
        g.fill(l, t, l + 1, t + 4, c);
        // правый верхний
        g.fill(r - 4, t, r, t + 1, c);
        g.fill(r - 1, t, r, t + 4, c);
        // левый нижний
        g.fill(l, b - 1, l + 4, b, c);
        g.fill(l, b - 4, l + 1, b, c);
        // правый нижний
        g.fill(r - 4, b - 1, r, b, c);
        g.fill(r - 1, b - 4, r, b, c);

        // плюс в центре
        g.fill(x - 2, y, x + 3, y + 1, c);
        g.fill(x, y - 2, x + 1, y + 3, c);
    }
}
