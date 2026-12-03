package ru.jjkdop.client;

import net.minecraft.client.Minecraft;

public final class ClientHooks {
    private ClientHooks() {}

    public static void openBook() {
        Minecraft.getInstance().setScreen(new TechniqueScreen());
    }
}
