package dev.almuddaththir.mex.registry;

import dev.almuddaththir.mex.Mex;
import dev.almuddaththir.mex.enchantment.MexCounterEnchantment;
import dev.almuddaththir.mex.enchantment.MexLungeEnchantment;
import dev.almuddaththir.mex.enchantment.MexMomentumEnchantment;
import dev.almuddaththir.mex.enchantment.MexPiercingEnchantment;
import dev.almuddaththir.mex.enchantment.MexSkydiveEnchantment;
import dev.almuddaththir.mex.enchantment.MexTidalEnchantment;
import net.minecraft.enchantment.Enchantment;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.fml.RegistryObject;

public final class MexEnchantments {
    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
        DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, Mex.MOD_ID);

    /** Existing: bounded forward propulsion on a charged thrust. */
    public static final RegistryObject<Enchantment> LUNGE =
        ENCHANTMENTS.register("lunge", MexLungeEnchantment::new);
    /** Armour penetration for thrusting weapons. */
    public static final RegistryObject<Enchantment> PIERCING =
        ENCHANTMENTS.register("piercing", MexPiercingEnchantment::new);
    /** Damage scales with movement speed and timing. */
    public static final RegistryObject<Enchantment> MOMENTUM =
        ENCHANTMENTS.register("momentum", MexMomentumEnchantment::new);
    /** Damage while wet; half in rain. */
    public static final RegistryObject<Enchantment> TIDAL =
        ENCHANTMENTS.register("tidal", MexTidalEnchantment::new);
    /** Damage shortly after being hit. */
    public static final RegistryObject<Enchantment> COUNTER =
        ENCHANTMENTS.register("counter", MexCounterEnchantment::new);
    /** Elytra dive-strike scaling. */
    public static final RegistryObject<Enchantment> SKYDIVE =
        ENCHANTMENTS.register("skydive", MexSkydiveEnchantment::new);

    public static void register(IEventBus modEventBus) {
        ENCHANTMENTS.register(modEventBus);
    }

    private MexEnchantments() {}
}
