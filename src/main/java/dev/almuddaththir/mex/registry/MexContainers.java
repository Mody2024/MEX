package dev.almuddaththir.mex.registry;

import dev.almuddaththir.mex.Mex;
import dev.almuddaththir.mex.container.AlloyContainer;
import dev.almuddaththir.mex.container.AssemblerContainer;
import dev.almuddaththir.mex.container.FoundryContainer;
import dev.almuddaththir.mex.container.GrinderContainer;
import dev.almuddaththir.mex.container.ProcessorContainer;
import dev.almuddaththir.mex.container.RuneContainer;
import dev.almuddaththir.mex.container.SalvageContainer;
import dev.almuddaththir.mex.container.TemperingContainer;
import dev.almuddaththir.mex.container.VaultlingContainer;
import net.minecraft.inventory.container.ContainerType;
import net.minecraftforge.common.extensions.IForgeContainerType;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Container type registry.
 *
 * <p>Machine containers are created client-side without a tile reference; the slot data
 * arrives through {@code IIntArray} tracking in the base container.</p>
 */
public final class MexContainers {
    public static final DeferredRegister<ContainerType<?>> CONTAINERS =
        DeferredRegister.create(ForgeRegistries.CONTAINERS, Mex.MOD_ID);

    public static final RegistryObject<ContainerType<VaultlingContainer>> VAULTLING =
        CONTAINERS.register("vaultling", () -> IForgeContainerType.create((windowId, inv, data) -> {
            int size = data.readVarInt();
            int entityId = data.readVarInt();
            return new VaultlingContainer(windowId, inv, size, entityId);
        }));

    public static final RegistryObject<ContainerType<FoundryContainer>> FOUNDRY =
        CONTAINERS.register("foundry", () -> IForgeContainerType.create(
            (windowId, inv, data) -> new FoundryContainer(windowId, inv,
                dev.almuddaththir.mex.container.MachineContainerBase.readPos(data),
                dev.almuddaththir.mex.container.MachineContainerBase.readSlotCount(data, 4))));

    public static final RegistryObject<ContainerType<GrinderContainer>> GRINDER =
        CONTAINERS.register("grinder", () -> IForgeContainerType.create(
            (windowId, inv, data) -> new GrinderContainer(windowId, inv,
                dev.almuddaththir.mex.container.MachineContainerBase.readPos(data),
                dev.almuddaththir.mex.container.MachineContainerBase.readSlotCount(data, 4))));

    public static final RegistryObject<ContainerType<AssemblerContainer>> ASSEMBLER =
        CONTAINERS.register("assembler", () -> IForgeContainerType.create(
            (windowId, inv, data) -> new AssemblerContainer(windowId, inv,
                dev.almuddaththir.mex.container.MachineContainerBase.readPos(data),
                dev.almuddaththir.mex.container.MachineContainerBase.readSlotCount(data, 7))));

    public static final RegistryObject<ContainerType<TemperingContainer>> TEMPERING =
        CONTAINERS.register("tempering", () -> IForgeContainerType.create(
            (windowId, inv, data) -> new TemperingContainer(windowId, inv,
                dev.almuddaththir.mex.container.MachineContainerBase.readPos(data),
                dev.almuddaththir.mex.container.MachineContainerBase.readSlotCount(data, 3))));

    public static final RegistryObject<ContainerType<SalvageContainer>> SALVAGE =
        CONTAINERS.register("salvage", () -> IForgeContainerType.create(
            (windowId, inv, data) -> new SalvageContainer(windowId, inv,
                dev.almuddaththir.mex.container.MachineContainerBase.readPos(data),
                dev.almuddaththir.mex.container.MachineContainerBase.readSlotCount(data, 3))));

    public static final RegistryObject<ContainerType<RuneContainer>> RUNE =
        CONTAINERS.register("rune", () -> IForgeContainerType.create(
            (windowId, inv, data) -> new RuneContainer(windowId, inv,
                dev.almuddaththir.mex.container.MachineContainerBase.readPos(data),
                dev.almuddaththir.mex.container.MachineContainerBase.readSlotCount(data, 4))));

    public static final RegistryObject<ContainerType<AlloyContainer>> ALLOY =
        CONTAINERS.register("alloy", () -> IForgeContainerType.create(
            (windowId, inv, data) -> new AlloyContainer(windowId, inv,
                dev.almuddaththir.mex.container.MachineContainerBase.readPos(data),
                dev.almuddaththir.mex.container.MachineContainerBase.readSlotCount(data, 5))));

    public static final RegistryObject<ContainerType<ProcessorContainer>> PROCESSOR =
        CONTAINERS.register("processor", () -> IForgeContainerType.create(
            (windowId, inv, data) -> new ProcessorContainer(windowId, inv,
                dev.almuddaththir.mex.container.MachineContainerBase.readPos(data),
                dev.almuddaththir.mex.container.MachineContainerBase.readSlotCount(data, 4))));

    private MexContainers() {
    }
}
