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

        Menu() { super(Component.literal("Judelow Sandbox")); }

        @Override
        protected void init() {
            x = width / 2 - 150;
            y = height / 2 - 75;
            for (int i = 0; i < Traps.LIST.length; i++) {
                String id = Traps.LIST[i][0];
                buttons[i] = addRenderableWidget(Button.builder(Component.literal(Traps.LIST[i][1]), b -> send(id))
                        .bounds(x + 12, y + 36 + i * 24, 118, 20).build());
            }
            addRenderableWidget(Button.builder(Component.literal("Undo last trap"), b -> send("undo"))
                    .bounds(x + 156, y + 120, 118, 20).build());
        }

        void send(String id) {
            minecraft.player.connection.sendCommand("judetrap " + id);
            onClose();
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            g.fill(x - 1, y - 1, x + 301, y + 151, 0xFFC9A227);
            g.fill(x, y, x + 300, y + 150, 0xF012142A);
            g.fill(x, y, x + 300, y + 24, 0xFF1F2342);
            g.fill(x + 142, y + 34, x + 290, y + 114, 0xFF1A1D36);
            g.drawCenteredString(font, "JUDELOW SANDBOX", x + 150, y + 8, 0xFFFFD75E);
            String[] info = Traps.LIST[0];
            for (int i = 0; i < buttons.length; i++)
                if (buttons[i].isHovered()) info = Traps.LIST[i];
            g.drawString(font, info[1], x + 150, y + 42, 0xFFFFFFFF);
            g.drawWordWrap(font, Component.literal(info[2]), x + 150, y + 58, 132, 0xFFB8BCD6);
            super.render(g, mx, my, delta);
        }

        @Override
        public boolean isPauseScreen() { return false; }
    }
}
