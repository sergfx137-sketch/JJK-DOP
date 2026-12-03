package ru.jjkdop.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import ru.jjkdop.mana.Technique;
import ru.jjkdop.net.Network;

/** Окно выбора класса. */
public class TechniqueScreen extends Screen {
    public TechniqueScreen() {
        super(Component.translatable("screen.jjkdop.title"));
    }

    @Override
    protected void init() {
        int top = height / 2 - 80;
        for (Technique t : Technique.values()) {
            addRenderableWidget(Button.builder(Component.translatable("technique.jjkdop." + t.key), button -> {
                        Network.CHANNEL.sendToServer(new Network.ChooseTechnique(t.ordinal()));
                        onClose();
                    })
                    .bounds(width / 2 - 100, top + t.ordinal() * 24, 200, 20)
                    .tooltip(Tooltip.create(Component.translatable("technique.jjkdop." + t.key + ".desc")))
                    .build());
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 100, 0xD9B8FF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
