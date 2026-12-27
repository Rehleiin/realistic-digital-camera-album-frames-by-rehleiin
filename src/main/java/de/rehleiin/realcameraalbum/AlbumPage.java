package de.rehleiin.realcameraalbum;

import com.itsthejimjam.realcamera.PhotoMode;
import com.itsthejimjam.realcamera.print.Print;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * One page of an album: the print glued to it, kept as the whole item so it comes out unchanged, a note, and the line
 * right under the photo. An empty line stands for who took the photo and when.
 */
public record AlbumPage(Optional<ItemStackTemplate> item, String note, String caption) {
    public static final int MAX_PAGES = 64;
    public static final int MAX_NOTE = 120;
    public static final int MAX_CAPTION = 40;
    public static final AlbumPage EMPTY = new AlbumPage(Optional.empty(), "", "");

    private static final Codec<AlbumPage> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStackTemplate.CODEC.optionalFieldOf("print").forGetter(AlbumPage::item),
            Codec.STRING.optionalFieldOf("note", "").forGetter(AlbumPage::note),
            Codec.STRING.optionalFieldOf("caption", "").forGetter(AlbumPage::caption)
    ).apply(i, AlbumPage::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, AlbumPage> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC), AlbumPage::item,
            ByteBufCodecs.STRING_UTF8, AlbumPage::note,
            ByteBufCodecs.STRING_UTF8, AlbumPage::caption,
            AlbumPage::new);

    public static final Codec<List<AlbumPage>> LIST_CODEC = CODEC.listOf(0, MAX_PAGES);
    public static final StreamCodec<RegistryFriendlyByteBuf, List<AlbumPage>> LIST_STREAM_CODEC =
            STREAM_CODEC.apply(ByteBufCodecs.list(MAX_PAGES));

    /** The photo on this page, or null. */
    public Print print() {
        return item.map(template -> template.get(PhotoMode.PRINT)).orElse(null);
    }

    public static List<AlbumPage> pages(ItemStack album) {
        return album.getOrDefault(RealCameraAlbum.PAGES, List.of());
    }

    public static AlbumPage at(ItemStack album, int index) {
        List<AlbumPage> pages = pages(album);
        return index >= 0 && index < pages.size() ? pages.get(index) : EMPTY;
    }

    public static void set(ItemStack album, int index, AlbumPage page) {
        List<AlbumPage> pages = new ArrayList<>(pages(album));
        while (pages.size() <= index) {
            pages.add(EMPTY);
        }
        pages.set(index, page);
        while (!pages.isEmpty() && pages.getLast().equals(EMPTY)) {
            pages.removeLast();
        }
        album.set(RealCameraAlbum.PAGES, List.copyOf(pages));
    }

    /** Left one of the pages the album was last opened at. */
    public static int openAt(ItemStack album) {
        int page = album.getOrDefault(RealCameraAlbum.OPEN_AT, 0);
        return page - page % 2;
    }

    public static int photoCount(ItemStack album) {
        return (int) pages(album).stream().filter(page -> page.item().isPresent()).count();
    }
}
