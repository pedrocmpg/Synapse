package dev.pedrocmpg.synapse.datagen;

import java.util.concurrent.CompletableFuture;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.registry.ModTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.EntityTypeTagsProvider;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public class ModEntityTagsProvider extends EntityTypeTagsProvider {
    public ModEntityTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup,
            ExistingFileHelper existingFileHelper) {
        super(output, lookup, Synapse.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        // O c:bosses só tem o dragão e o wither; Warden e Elder Guardian entram à parte.
        tag(ModTags.NERVE_SIPHON_IMMUNE)
                .addTag(Tags.EntityTypes.BOSSES)
                .add(EntityType.WARDEN, EntityType.ELDER_GUARDIAN);
    }
}
