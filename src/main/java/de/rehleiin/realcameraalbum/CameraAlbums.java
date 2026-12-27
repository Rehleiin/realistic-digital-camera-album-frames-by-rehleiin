package de.rehleiin.realcameraalbum;

import com.itsthejimjam.realcamera.PhotoMode;
import com.itsthejimjam.realcamera.print.Album;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

/** The camera mod's own album, to move the photos in it to ours. */
public final class CameraAlbums {
    /** Longer lines would not fit under a photo. */
    private static final int SHORT_LINE = 20;

    private CameraAlbums() {
    }

    public static boolean is(ItemStack stack) {
        return Album.is(stack);
    }

    static List<AlbumPage> photos(ItemStack album) {
        return Album.pages(album).stream().map(CameraAlbums::page).toList();
    }

    private static AlbumPage page(Album.Page page) {
        ItemStack print = new ItemStack(PhotoMode.PRINT_ITEM);
        print.set(PhotoMode.PRINT, page.print());
        Optional<ItemStackTemplate> item = Optional.of(ItemStackTemplate.fromNonEmptyStack(PhotoFrames.protect(print), 1));
        boolean fits = page.note().length() <= SHORT_LINE;
        return new AlbumPage(item, fits ? "" : page.note(), fits ? page.note() : "");
    }

    static void removeFirst(ItemStack album, int count) {
        List<Album.Page> rest = Album.pages(album).stream().skip(count).toList();
        if (rest.isEmpty()) {
            album.remove(PhotoMode.ALBUM_PAGES);
        } else {
            album.set(PhotoMode.ALBUM_PAGES, rest);
        }
    }
}
