package dev.almuddaththir.mex;

import dev.almuddaththir.mex.registry.MexEnchantments;
import dev.almuddaththir.mex.registry.MexItems;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Mex.MOD_ID)
public final class Mex {
    public static final String MOD_ID = "mex";

    public Mex() {
        net.minecraftforge.eventbus.api.IEventBus modEventBus =
            FMLJavaModLoadingContext.get().getModEventBus();
        MexItems.ITEMS.register(modEventBus);
        MexEnchantments.register(modEventBus);
    }
}
