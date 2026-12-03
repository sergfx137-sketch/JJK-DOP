package ru.jjkdop;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import ru.jjkdop.content.ModContent;
import ru.jjkdop.net.Network;

@Mod(JjkDop.ID)
public class JjkDop {
    public static final String ID = "jjkdop";

    public JjkDop() {
        ModContent.register(FMLJavaModLoadingContext.get().getModEventBus());
        Network.register();
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(ID, path);
    }
}
