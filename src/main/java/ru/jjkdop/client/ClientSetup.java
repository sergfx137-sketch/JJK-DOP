package ru.jjkdop.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import ru.jjkdop.JjkDop;
import ru.jjkdop.content.CubeItem;
import ru.jjkdop.content.CubeKeeper;
import ru.jjkdop.content.ModContent;

@Mod.EventBusSubscriber(modid = JjkDop.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(ModContent.PRISON_CUBE.get(), JjkDop.id("filled"),
                (stack, level, entity, seed) -> CubeItem.isFilled(stack) ? 1 : 0));
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModContent.CUBE_KEEPER.get(), KeeperRenderer::new);
    }

    private static class KeeperRenderer extends HumanoidMobRenderer<CubeKeeper, HumanoidModel<CubeKeeper>> {
        private static final ResourceLocation TEXTURE = JjkDop.id("textures/entity/cube_keeper.png");

        KeeperRenderer(EntityRendererProvider.Context context) {
            super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        }

        @Override
        public ResourceLocation getTextureLocation(CubeKeeper entity) {
            return TEXTURE;
        }
    }
}
