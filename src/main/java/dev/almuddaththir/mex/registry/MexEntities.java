package dev.almuddaththir.mex.registry;

import dev.almuddaththir.mex.Mex;
import dev.almuddaththir.mex.entity.VaultlingEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EntityClassification;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** Entity type registry. */
public final class MexEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
        DeferredRegister.create(ForgeRegistries.ENTITIES, Mex.MOD_ID);

    public static final RegistryObject<EntityType<VaultlingEntity>> VAULTLING =
        ENTITIES.register("vaultling", () -> EntityType.Builder
            .<VaultlingEntity>create(VaultlingEntity::new, EntityClassification.CREATURE)
            .size(0.85F, 0.85F)
            .trackingRange(10)
            .build(new ResourceLocation(Mex.MOD_ID, "vaultling").toString()));

    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(VAULTLING.get(), VaultlingEntity.registerAttributes().create());
    }

    private MexEntities() {
    }
}
