package dev.pedrocmpg.synapse.registry;

import com.mojang.serialization.Codec;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.augment.Stress;
import dev.pedrocmpg.synapse.conduit.SideConfig;
import dev.pedrocmpg.synapse.conduit.item.FilterConfig;
import dev.pedrocmpg.synapse.machine.side.MachineConfig;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Synapse.MODID);

    /** FE guardado num bloco retirado com a wrench ou com silk touch. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ENERGY =
            COMPONENTS.register("energy", () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build());

    /** Configuração das faces de um conduit retirado com a wrench ou com silk touch. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SideConfig>> SIDE_CONFIG =
            COMPONENTS.register("side_config", () -> DataComponentType.<SideConfig>builder()
                    .persistent(SideConfig.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodec(SideConfig.CODEC))
                    .build());

    /** Faces e redstone de uma máquina retirada com a wrench ou com silk touch. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MachineConfig>> MACHINE_CONFIG =
            COMPONENTS.register("machine_config", () -> DataComponentType.<MachineConfig>builder()
                    .persistent(MachineConfig.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodec(MachineConfig.CODEC))
                    .build());

    /** Os augments de uma máquina retirada com a wrench ou com silk touch. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> AUGMENTS =
            COMPONENTS.register("augments", () -> DataComponentType.<ItemContainerContents>builder()
                    .persistent(ItemContainerContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC)
                    .cacheEncoding()
                    .build());

    /** O estresse da máquina: vai no item para que retirá-la não o zere. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Stress>> STRESS =
            COMPONENTS.register("stress", () -> DataComponentType.<Stress>builder()
                    .persistent(Stress.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodec(Stress.CODEC))
                    .build());

    /** O conteúdo de um Receptor (filtro do item axon). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<FilterConfig>> FILTER =
            COMPONENTS.register("filter", () -> DataComponentType.<FilterConfig>builder()
                    .persistent(FilterConfig.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodec(FilterConfig.CODEC))
                    .build());

    /** Só nos itens fantasma da GUI do Receptor: marca uma entrada que vale por uma tag, não pelo item. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> FILTER_TAG =
            COMPONENTS.register("filter_tag", () -> DataComponentType.<ResourceLocation>builder()
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC)
                    .build());

    private ModDataComponents() {}
}
