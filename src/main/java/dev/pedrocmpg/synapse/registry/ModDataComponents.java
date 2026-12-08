package dev.pedrocmpg.synapse.registry;

import com.mojang.serialization.Codec;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.SideConfig;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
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

    private ModDataComponents() {}
}
