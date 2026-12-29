package dev.pedrocmpg.synapse.datagen;

import java.util.Arrays;

import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;

/**
 * O material principal da receita de um bloco com tier. A receita pede a {@code tag}; quebrar o bloco sem
 * wrench nem silk touch devolve uma unidade do {@code item}. Os dois providers puxam daqui, para o drop nunca
 * valer mais que o bloco.
 */
record MainMaterial(ItemLike item, TagKey<Item> tag) {
    /** Pilares: o bruto no primeiro tier, o Engram anterior nos demais. */
    static MainMaterial pylon(SynapseTier tier) {
        return tier.previous().map(MainMaterial::engram).orElseGet(() -> {
            SynapseOre ore = Arrays.stream(SynapseOre.values()).filter(o -> o.tier() == tier).findFirst().orElseThrow();
            return new MainMaterial(ModItems.RAW_MATERIALS.get(ore).get(), ore.rawTag());
        });
    }

    /** Geradores e máquinas de processamento: o Engram do próprio tier. */
    static MainMaterial machine(SynapseTier tier) {
        return engram(tier);
    }

    private static MainMaterial engram(SynapseTier tier) {
        return new MainMaterial(ModItems.ENGRAMS.get(tier).get(), ModItems.engramTag(tier));
    }
}
