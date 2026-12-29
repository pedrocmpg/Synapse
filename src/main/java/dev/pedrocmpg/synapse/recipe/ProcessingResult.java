package dev.pedrocmpg.synapse.recipe;

import java.util.Comparator;
import java.util.List;
import java.util.stream.StreamSupport;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.pedrocmpg.synapse.config.SynapseConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * O resultado de uma receita: um item fixo ou "um item desta tag", para materiais que só existem com outro mod.
 * Com vários mods na tag, vale a ordem de {@code processing.preferredMods}. O cliente recebe o item já escolhido.
 */
public record ProcessingResult(Either<ItemStack, Tagged> value) {
    public record Tagged(TagKey<Item> tag, int count) {
        private static final Codec<Tagged> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                TagKey.codec(Registries.ITEM).fieldOf("tag").forGetter(Tagged::tag),
                ExtraCodecs.intRange(1, 99).optionalFieldOf("count", 1).forGetter(Tagged::count)
        ).apply(instance, Tagged::new));

        private ItemStack resolve() {
            List<? extends String> preferred = SynapseConfig.PROCESSING_PREFERRED_MODS.get();
            return StreamSupport.stream(BuiltInRegistries.ITEM.getTagOrEmpty(tag).spliterator(), false)
                    .min(Comparator.comparingInt((Holder<Item> item) -> {
                        int index = preferred.indexOf(id(item.value()).getNamespace());
                        return index < 0 ? Integer.MAX_VALUE : index;
                    }).thenComparing(item -> id(item.value())))
                    .map(item -> new ItemStack(item, count))
                    .orElse(ItemStack.EMPTY);
        }

        private static ResourceLocation id(Item item) {
            return BuiltInRegistries.ITEM.getKey(item);
        }
    }

    public static final Codec<ProcessingResult> CODEC = Codec.either(ItemStack.STRICT_CODEC, Tagged.CODEC)
            .xmap(ProcessingResult::new, ProcessingResult::value);

    public static final StreamCodec<RegistryFriendlyByteBuf, ProcessingResult> STREAM_CODEC =
            ItemStack.OPTIONAL_STREAM_CODEC.map(ProcessingResult::of, ProcessingResult::stack);

    public static ProcessingResult of(ItemStack stack) {
        return new ProcessingResult(Either.left(stack));
    }

    public static ProcessingResult of(TagKey<Item> tag, int count) {
        return new ProcessingResult(Either.right(new Tagged(tag, count)));
    }

    /** O item produzido; vazio só se a tag não tiver nada. */
    public ItemStack stack() {
        return value.map(stack -> stack, Tagged::resolve);
    }
}
