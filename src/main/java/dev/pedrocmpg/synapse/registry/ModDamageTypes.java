package dev.pedrocmpg.synapse.registry;

import dev.pedrocmpg.synapse.Synapse;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;

/** Tipos de dano do mod. São dados de datapack: os valores saem do datagen. */
public final class ModDamageTypes {
    public static final ResourceKey<DamageType> NERVE_SIPHON = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Synapse.MODID, "nerve_siphon"));

    private ModDamageTypes() {}
}
