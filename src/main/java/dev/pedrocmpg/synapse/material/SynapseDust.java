package dev.pedrocmpg.synapse.material;

import java.util.Locale;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Os dusts próprios do mod, só dos metais do vanilla. Os dos demais metais vêm de outros mods, pelas tags. */
public enum SynapseDust {
    IRON("Iron", 0xE0D6CF, Items.IRON_INGOT),
    GOLD("Gold", 0xFDD63A, Items.GOLD_INGOT),
    COPPER("Copper", 0xE77C56, Items.COPPER_INGOT);

    private final String displayName;
    private final int color;
    private final Item ingot;

    SynapseDust(String displayName, int color, Item ingot) {
        this.displayName = displayName;
        this.color = color;
        this.ingot = ingot;
    }

    /** O nome do metal nas tags comuns. */
    public String metal() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String id() {
        return metal() + "_dust";
    }

    public String displayName() {
        return displayName + " Dust";
    }

    /** Cor opaca em 0xAARRGGBB. */
    public int argb() {
        return 0xFF000000 | color;
    }

    public Item ingot() {
        return ingot;
    }

    public TagKey<Item> tag() {
        return ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "dusts/" + metal()));
    }
}
