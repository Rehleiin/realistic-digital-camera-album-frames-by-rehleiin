package de.rehleiin.realcameraalbum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record WriteNotePayload(int containerId, int page, String note) implements CustomPacketPayload {
    public static final Type<WriteNotePayload> TYPE = new Type<>(RealCameraAlbum.id("write_note"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WriteNotePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WriteNotePayload::containerId,
            ByteBufCodecs.VAR_INT, WriteNotePayload::page,
            ByteBufCodecs.STRING_UTF8, WriteNotePayload::note,
            WriteNotePayload::new);

    @Override
    public Type<WriteNotePayload> type() {
        return TYPE;
    }
}
