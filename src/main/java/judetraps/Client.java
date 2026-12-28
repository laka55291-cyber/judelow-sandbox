package judetraps;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class Client implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping open = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "Open trap menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (open.consumeClick()) if (mc.player != null) mc.setScreen(new Menu());
        });
    }

    static class Menu extends Screen {
        int x, y;
        final Button[] buttons = new Button[Traps.LIST.length];

        Menu() { super(Component.literal("Traps")); }

        @Override
        protected void init() {
            x = width / 2 - 160;
            y = height / 2 - 90;
            for (int i = 0; i < Traps.LIST.length; i++) {
                String id = Traps.LIST[i][0];
                buttons[i] = addRenderableWidget(Button.builder(Component.literal(Traps.LIST[i][1]), b -> send(id))
                        .bounds(x + 10, y + 45 + i * 22, 120, 20).build());
            }
            addRenderableWidget(Button.builder(Component.literal("REMOVE TRAPS"), b -> send("clear"))
                    .bounds(x + 170, y + 140, 120, 20).build());
        }

        void send(String id) {
            minecraft.player.connection.sendCommand("judetrap " + id);
            onClose();
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            g.fill(x - 2, y - 2, x + 322, y + 182, 0xFFC9A227);
            g.fill(x, y, x + 320, y + 180, 0xFF12142A);
            g.fill(x + 8, y + 6, x + 62, y + 22, 0xFF3D6FD1);
            g.fill(x + 9, y + 7, x + 61, y + 21, 0xFF1B1E3A);
            g.drawString(font, "TRAPS", x + 20, y + 10, 0xFFFFFFFF);
            g.drawString(font, "> TRAPS  " + Traps.LIST.length, x + 12, y + 31, 0xFFC9A227);
            String[] info = Traps.LIST[0];
            for (int i = 0; i < buttons.length; i++)
                if (buttons[i].isHovered()) info = Traps.LIST[i];
            g.drawString(font, info[1], x + 142, y + 45, 0xFFFFFFFF);
            g.drawWordWrap(font, Component.literal(info[2]), x + 142, y + 62, 165, 0xFFAAAAAA);
            super.render(g, mx, my, delta);
        }

        @Override
        public boolean isPauseScreen() { return false; }
    }
}
