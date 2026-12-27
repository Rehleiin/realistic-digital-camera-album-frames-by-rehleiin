package de.rehleiin.realcameraalbum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Changes which part of its photo a standing frame shows, and where it looks. */
public record AdjustFramePayload(int entity, Cutout cutout, int turn) implements CustomPacketPayload {
    public static final Type<AdjustFramePayload> TYPE = new Type<>(RealCameraAlbum.id("adjust_frame"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AdjustFramePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AdjustFramePayload::entity,
            Cutout.STREAM_CODEC, AdjustFramePayload::cutout,
            ByteBufCodecs.VAR_INT, AdjustFramePayload::turn,
            AdjustFramePayload::new);

    @Override
    public Type<AdjustFramePayload> type() {
        return TYPE;
    }
}
