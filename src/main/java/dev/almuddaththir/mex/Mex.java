package dev.almuddaththir.mex;

import dev.almuddaththir.mex.registry.MexItems;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Mex.MOD_ID)
public final class Mex {
    public static final String MOD_ID = "mex";
    public Mex() {
        MexItems.ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
    }
}
