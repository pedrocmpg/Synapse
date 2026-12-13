package dev.pedrocmpg.synapse.conduit.item;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * O conteúdo de um Receptor: uma lista de entradas, cada uma um item ou uma tag, e se ela vale como whitelist
 * ou blacklist. A lista mantém as posições vazias, para as entradas continuarem nos slots em que o jogador as pôs.
 *
 * @param matchComponents só no Advanced: comparar também os componentes do item (encantamentos, dano etc.)
 */
public record FilterConfig(boolean blacklist, boolean matchComponents, List<Entry> entries) {
    public static final FilterConfig EMPTY = new FilterConfig(false, false, List.of());

    public static final Codec<FilterConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("blacklist", false).forGetter(FilterConfig::blacklist),
            Codec.BOOL.optionalFieldOf("matchComponents", false).forGetter(FilterConfig::matchComponents),
            Entry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(FilterConfig::entries))
            .apply(instance, FilterConfig::new));

    public FilterConfig {
        entries = List.copyOf(entries);
    }

    /**
     * Se o item passa. Whitelist: só o que casa com alguma entrada (sem entradas, nada passa). Blacklist: tudo
     * menos o que casa.
     */
    public boolean allows(ItemStack candidate, boolean advanced) {
        // O Basic só compara o item: ignora tags e componentes, qualquer que seja o que o componente guarde.
        boolean components = advanced && matchComponents;
        boolean listed = entries.stream().anyMatch(entry -> (advanced || entry.tag().isEmpty())
                && entry.matches(candidate, components));
        return listed != blacklist;
    }

    /**
     * Uma entrada: um item, ou uma tag (e então o item é só o ícone). O item de entrada guarda os componentes
     * que valem quando eles são comparados.
     */
    public record Entry(ItemStack stack, Optional<ResourceLocation> tag) {
        public static final Entry EMPTY = new Entry(ItemStack.EMPTY, Optional.empty());

        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("item", ItemStack.EMPTY).forGetter(Entry::stack),
                ResourceLocation.CODEC.optionalFieldOf("tag").forGetter(Entry::tag))
                .apply(instance, Entry::new));

        public boolean isEmpty() {
            return stack.isEmpty();
        }

        boolean matches(ItemStack candidate, boolean components) {
            if (stack.isEmpty()) {
                return false;
            }
            if (tag.isPresent()) {
                return candidate.is(TagKey.<Item>create(Registries.ITEM, tag.get()));
            }
            return components ? ItemStack.isSameItemSameComponents(stack, candidate)
                    : ItemStack.isSameItem(stack, candidate);
        }

        // ItemStack compara por identidade; o componente precisa comparar por conteúdo.
        @Override
        public boolean equals(Object other) {
            return other instanceof Entry entry && ItemStack.matches(stack, entry.stack) && tag.equals(entry.tag);
        }

        @Override
        public int hashCode() {
            return 31 * ItemStack.hashItemAndComponents(stack) + tag.hashCode();
        }
    }
}
