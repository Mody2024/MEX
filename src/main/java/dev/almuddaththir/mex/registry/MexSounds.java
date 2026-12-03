package dev.almuddaththir.mex.registry;

import dev.almuddaththir.mex.Mex;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * MEX's own sound events, backed by files under {@code assets/mex/sounds}.
 *
 * <p>The Vaultling used to borrow zombie and phantom audio. These six events give the
 * companion its own voice: idle servo hum, impact, power-down death, a rejection buzz when
 * the vault is full or filtered, a deposit chime, and a station-link pulse.</p>
 */
public final class MexSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
        DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Mex.MOD_ID);

    public static final RegistryObject<SoundEvent> VAULTLING_AMBIENT =
        register("vaultling.ambient");
    public static final RegistryObject<SoundEvent> VAULTLING_HURT =
        register("vaultling.hurt");
    public static final RegistryObject<SoundEvent> VAULTLING_DEATH =
        register("vaultling.death");
    public static final RegistryObject<SoundEvent> VAULTLING_REJECT =
        register("vaultling.reject");
    public static final RegistryObject<SoundEvent> VAULTLING_DEPOSIT =
        register("vaultling.deposit");
    public static final RegistryObject<SoundEvent> VAULTLING_LINK =
        register("vaultling.link");

    private static RegistryObject<SoundEvent> register(String id) {
        return SOUNDS.register(id, () -> new SoundEvent(new ResourceLocation(Mex.MOD_ID, id)));
    }

    private MexSounds() {
    }
}
