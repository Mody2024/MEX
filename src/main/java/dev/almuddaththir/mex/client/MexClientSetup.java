package dev.almuddaththir.mex.client;

import dev.almuddaththir.mex.client.screen.AlloyScreen;
import dev.almuddaththir.mex.client.screen.AssemblerScreen;
import dev.almuddaththir.mex.client.screen.FoundryScreen;
import dev.almuddaththir.mex.client.screen.GrinderScreen;
import dev.almuddaththir.mex.client.screen.ProcessorScreen;
import dev.almuddaththir.mex.client.screen.RuneScreen;
import dev.almuddaththir.mex.client.screen.SalvageScreen;
import dev.almuddaththir.mex.client.screen.TemperingScreen;
import dev.almuddaththir.mex.client.screen.VaultlingScreen;
import dev.almuddaththir.mex.registry.MexContainers;
import net.minecraft.client.gui.ScreenManager;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;

/** Client-only bootstrapping: screens and entity renderers. */
@OnlyIn(Dist.CLIENT)
public final class MexClientSetup {
    private MexClientSetup() {
    }

    public static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ScreenManager.registerFactory(MexContainers.FOUNDRY.get(), FoundryScreen::new);
            ScreenManager.registerFactory(MexContainers.GRINDER.get(), GrinderScreen::new);
            ScreenManager.registerFactory(MexContainers.ASSEMBLER.get(), AssemblerScreen::new);
            ScreenManager.registerFactory(MexContainers.TEMPERING.get(), TemperingScreen::new);
            ScreenManager.registerFactory(MexContainers.SALVAGE.get(), SalvageScreen::new);
            ScreenManager.registerFactory(MexContainers.RUNE.get(), RuneScreen::new);
            ScreenManager.registerFactory(MexContainers.ALLOY.get(), AlloyScreen::new);
            ScreenManager.registerFactory(MexContainers.PROCESSOR.get(), ProcessorScreen::new);
            ScreenManager.registerFactory(MexContainers.VAULTLING.get(), VaultlingScreen::new);
        });
    }

    public static void registerScreens(FMLClientSetupEvent event) {
        // Screens are registered in clientSetup; kept for explicit event ordering.
    }

    public static void registerRenderers(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            RenderingRegistry.registerEntityRenderingHandler(
                dev.almuddaththir.mex.registry.MexEntities.VAULTLING.get(),
                dev.almuddaththir.mex.client.render.VaultlingRenderer::new);
            for (String id : dev.almuddaththir.mex.registry.MexCreatures.ids()) {
                net.minecraft.entity.EntityType<dev.almuddaththir.mex.entity.MexCreatureEntity> type =
                    dev.almuddaththir.mex.registry.MexCreatures.type(id);
                if (type != null) {
                    // Each archetype gets its own renderer instance, rig and texture.
                    final String archetypeId = id;
                    RenderingRegistry.registerEntityRenderingHandler(type,
                        manager -> new dev.almuddaththir.mex.client.render.CreatureRenderer(
                            manager, archetypeId));
                }
            }
        });
    }

    @SubscribeEvent
    public static void loadComplete(FMLLoadCompleteEvent event) {
        // Post-load hooks (API availability checks) are handled by MexCompat.
    }

    public static EntityRendererManager unusedRendererManager() {
        return net.minecraft.client.Minecraft.getInstance().getRenderManager();
    }
}
