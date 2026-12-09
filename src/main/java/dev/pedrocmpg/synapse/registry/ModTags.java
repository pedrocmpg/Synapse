package dev.pedrocmpg.synapse.registry;

import dev.pedrocmpg.synapse.Synapse;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;

/** Tags próprias do mod (as tags comuns {@code c:} ficam com o conteúdo de cada uma). */
public final class ModTags {
    /** Entidades que o Nerve Siphon nunca drena. */
    public static final TagKey<EntityType<?>> NERVE_SIPHON_IMMUNE = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(Synapse.MODID, "nerve_siphon_immune"));

    private ModTags() {}
}
