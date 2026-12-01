package com.modforge.studio.net;

import com.modforge.studio.ModForgeStudio;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Full project document, sent from the authoring client to the server when Apply is pressed. */
public record ApplyProjectPayload(String json) implements CustomPacketPayload {
    /** Server-side guard against absurd packets; a real project is a few hundred kilobytes at most. */
    public static final int MAX_JSON = 4_000_000;

    public static final CustomPacketPayload.Type<ApplyProjectPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ModForgeStudio.MODID, "apply_project"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ApplyProjectPayload> CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.stringUtf8(MAX_JSON), ApplyProjectPayload::json,
                    ApplyProjectPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
