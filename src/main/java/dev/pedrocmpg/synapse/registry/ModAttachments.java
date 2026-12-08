package dev.pedrocmpg.synapse.registry;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.network.ConduitNetworkManager;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Synapse.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ConduitNetworkManager>> CONDUIT_NETWORKS =
            ATTACHMENTS.register("conduit_networks", () -> AttachmentType
                    .builder(holder -> new ConduitNetworkManager((ServerLevel) holder))
                    .build());

    private ModAttachments() {}
}
