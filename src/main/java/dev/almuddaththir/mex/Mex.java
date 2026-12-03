package dev.almuddaththir.mex;

import dev.almuddaththir.mex.event.MexCommonEvents;
import dev.almuddaththir.mex.machine.MachineRecipes;
import dev.almuddaththir.mex.registry.MexBlocks;
import dev.almuddaththir.mex.registry.MexContainers;
import dev.almuddaththir.mex.registry.MexEnchantments;
import dev.almuddaththir.mex.registry.MexEntities;
import dev.almuddaththir.mex.registry.MexItems;
import dev.almuddaththir.mex.registry.MexTiles;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * MEX — Minecraft Expanded. Main entry point.
 *
 * <p>Registers every content registry on the mod event bus and installs the
 * gameplay event handlers on the Forge bus. Each subsystem is a real implementation:
 * weapons, machines with GUIs, the Vaultling companion, the Codex, and world content.</p>
 */
@Mod(Mex.MOD_ID)
public final class Mex {
    public static final String MOD_ID = "mex";
    public static final Logger LOGGER = LogManager.getLogger("MEX");

    public Mex() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        // Register all archetype EntityTypes before Forge fires RegistryEvent.Register.
        dev.almuddaththir.mex.registry.MexCreatures.initialize();
        MexItems.ITEMS.register(bus);
        MexBlocks.BLOCKS.register(bus);
        MexTiles.TILES.register(bus);
        MexContainers.CONTAINERS.register(bus);
        MexEntities.ENTITIES.register(bus);
        MexEnchantments.register(bus);
        dev.almuddaththir.mex.registry.MexSounds.SOUNDS.register(bus);
        bus.addListener(this::setup);
        bus.addListener(MexEntities::attributes);
        bus.addListener(dev.almuddaththir.mex.client.MexClientSetup::clientSetup);
        bus.addListener(dev.almuddaththir.mex.client.MexClientSetup::registerScreens);
        bus.addListener(dev.almuddaththir.mex.client.MexClientSetup::registerRenderers);
        MinecraftForge.EVENT_BUS.register(MexCommonEvents.class);
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist == net.minecraftforge.api.distmarker.Dist.CLIENT) {
            // Client-only world rendering (the Traverse Rig cable). Registered from common
            // setup behind a dist check so a dedicated server never touches it.
            MinecraftForge.EVENT_BUS.register(
                dev.almuddaththir.mex.client.render.TraverseRigRenderer.class);
        }
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(
            net.minecraftforge.fml.config.ModConfig.Type.COMMON, MexConfig.COMMON_SPEC, "mex-common.toml");
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(
            net.minecraftforge.fml.config.ModConfig.Type.CLIENT, MexConfig.CLIENT_SPEC, "mex-client.toml");
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            MachineRecipes.init();
            dev.almuddaththir.mex.world.MexWorldGen.bootstrap();
            dev.almuddaththir.mex.net.MexNetwork.register();
            dev.almuddaththir.mex.compat.MexCompat.detect();
        });
        LOGGER.info("MEX initialised: {} weapon families across {} materials",
            dev.almuddaththir.mex.weapon.WeaponFamily.values().length,
            MexItems.CRAFTABLE_MATERIALS.length);
    }
}
