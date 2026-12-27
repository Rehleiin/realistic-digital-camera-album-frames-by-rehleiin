package de.rehleiin.realcameraalbum;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Changes the note of a page, the line under its photo, or the title of the album for page {@link AlbumMenu#TITLE}. */
public record WritePagePayload(int containerId, int page, boolean caption, String text) implements CustomPacketPayload {
    public static final Type<WritePagePayload> TYPE = new Type<>(RealCameraAlbum.id("write_page"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WritePagePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WritePagePayload::containerId,
            ByteBufCodecs.VAR_INT, WritePagePayload::page,
            ByteBufCodecs.BOOL, WritePagePayload::caption,
            ByteBufCodecs.STRING_UTF8, WritePagePayload::text,
            WritePagePayload::new);

    @Override
    public Type<WritePagePayload> type() {
        return TYPE;
    }
}
