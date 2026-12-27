package de.rehleiin.realcameraalbum;

import com.itsthejimjam.realcamera.PhotoMode;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

/** The open album, from the inventory, where its slot stays locked meanwhile, or from where it stands in the world. */
public class AlbumMenu extends AbstractContainerMenu {
    public static final int WIDTH = 292;
    public static final int HEIGHT = 241;
    public static final int INVENTORY_X = 66;
    public static final int INVENTORY_Y = 159;

    /** Menu button ids: turn back, turn forward, then one glue and one peel button for every page. */
    public static final int BACK = 0;
    public static final int FORWARD = 1;
    private static final int GLUE = 100;
    private static final int PEEL = 200;
    /** Written instead of a page number to change the title of the album. */
    public static final int TITLE = -1;
    public static final int MAX_TITLE = 40;
    private static final int NO_SLOT = -1;

    private final Inventory inventory;
    private final int albumSlot;
    private final StandingEntity standing;
    private final DataSlot leftPage = addDataSlot(DataSlot.standalone());

    public AlbumMenu(int id, Inventory inventory, int place) {
        super(RealCameraAlbum.ALBUM_MENU, id);
        this.inventory = inventory;
        this.albumSlot = place >= 0 ? place : NO_SLOT;
        this.standing = place < 0 && inventory.player.level().getEntity(-1 - place) instanceof StandingEntity entity ? entity : null;
        leftPage.set(AlbumPage.openAt(album()));
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(slot(9 + row * 9 + column, INVENTORY_X + column * 18, INVENTORY_Y + row * 18, true));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(slot(column, INVENTORY_X + column * 18, INVENTORY_Y + 58, true));
        }
        if (albumSlot == Inventory.SLOT_OFFHAND) {
            // Never shown, only keeps the client up to date about the album in the other hand.
            addSlot(slot(albumSlot, 0, 0, false));
        }
    }

    private Slot slot(int index, int x, int y, boolean shown) {
        boolean locked = index == albumSlot;
        return new Slot((Container) inventory, index, x, y) {
            @Override
            public boolean mayPickup(Player player) {
                return !locked;
            }

            @Override
            public boolean mayPlace(ItemStack stack) {
                return !locked;
            }

            @Override
            public boolean isActive() {
                return shown;
            }
        };
    }

    public static int glueButton(int page) {
        return GLUE + page;
    }

    public static int peelButton(int page) {
        return PEEL + page;
    }

    /** The place to open an album from that stands in the world. Slots count from 0, entities below that. */
    static int standing(StandingEntity entity) {
        return -1 - entity.getId();
    }

    public ItemStack album() {
        if (albumSlot != NO_SLOT) {
            return inventory.getItem(albumSlot);
        }
        return standing == null ? ItemStack.EMPTY : standing.getItem();
    }

    private void store(int index, AlbumPage page) {
        change(album -> AlbumPage.set(album, index, page));
    }

    private void change(Consumer<ItemStack> change) {
        ItemStack album = standing == null ? album() : album().copy();
        change.accept(album);
        if (standing != null) {
            standing.setItem(album);
        }
    }

    private void openAt(int left) {
        leftPage.set(left);
        // Lying open in the world, the album shows these two pages.
        change(album -> album.set(RealCameraAlbum.OPEN_AT, left));
    }

    public boolean isAlbumSlot(Slot slot) {
        return slot.container == inventory && slot.getContainerSlot() == albumSlot;
    }

    /** Index of the page on the left, always even. */
    public int leftPage() {
        return leftPage.get();
    }

    @Override
    public boolean stillValid(Player player) {
        return album().is(RealCameraAlbum.PHOTO_ALBUM) && (standing == null || standing.inReach(player));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BACK || id == FORWARD) {
            int target = leftPage() + (id == BACK ? -2 : 2);
            if (target < 0 || target >= AlbumPage.MAX_PAGES) {
                return false;
            }
            if (!stillValid(player)) {
                return false;
            }
            openAt(target);
            sound(player, SoundEvents.BOOK_PAGE_TURN);
            return true;
        }
        if (id >= GLUE && id < GLUE + AlbumPage.MAX_PAGES) {
            return glue(player, id - GLUE, getCarried());
        }
        if (id >= PEEL && id < PEEL + AlbumPage.MAX_PAGES) {
            return peel(player, id - PEEL);
        }
        return false;
    }

    private boolean glue(Player player, int index, ItemStack prints) {
        if (CameraAlbums.is(prints)) {
            return takeOver(player, index, prints);
        }
        if (!stillValid(player) || !prints.has(PhotoMode.PRINT)) {
            return false;
        }
        AlbumPage page = AlbumPage.at(album(), index);
        if (page.item().isPresent()) {
            return false;
        }
        store(index, new AlbumPage(Optional.of(ItemStackTemplate.fromNonEmptyStack(prints, 1)), page.note(), ""));
        prints.shrink(1);
        sound(player, SoundEvents.SLIME_BLOCK_PLACE);
        return true;
    }

    /** Moves the photos of the camera mod's own album to the free pages from this one on, as many as fit. */
    private boolean takeOver(Player player, int from, ItemStack other) {
        List<AlbumPage> photos = CameraAlbums.photos(other);
        if (!stillValid(player) || photos.isEmpty()) {
            return false;
        }
        int moved = 0;
        for (int step = 0; step < AlbumPage.MAX_PAGES && moved < photos.size(); step++) {
            int index = (from + step) % AlbumPage.MAX_PAGES;
            if (AlbumPage.at(album(), index).equals(AlbumPage.EMPTY)) {
                store(index, photos.get(moved++));
            }
        }
        if (moved == 0) {
            return false;
        }
        CameraAlbums.removeFirst(other, moved);
        sound(player, SoundEvents.SLIME_BLOCK_PLACE);
        return true;
    }

    private boolean peel(Player player, int index) {
        if (!stillValid(player)) {
            return false;
        }
        AlbumPage page = AlbumPage.at(album(), index);
        if (page.item().isEmpty()) {
            return false;
        }
        // What was written belongs to the photo, so the page is blank again.
        store(index, AlbumPage.EMPTY);
        player.getInventory().placeItemBackInInventory(page.item().get().create(), Prediction.SERVER_ONLY);
        sound(player, SoundEvents.BOOK_PAGE_TURN);
        return true;
    }

    public void write(int index, boolean caption, String text) {
        if (!album().is(RealCameraAlbum.PHOTO_ALBUM)) {
            return;
        }
        if (index == TITLE) {
            title(text.strip());
            return;
        }
        if (index < 0 || index >= AlbumPage.MAX_PAGES) {
            return;
        }
        AlbumPage page = AlbumPage.at(album(), index);
        int limit = caption ? AlbumPage.MAX_CAPTION : AlbumPage.MAX_NOTE;
        String cut = text.length() > limit ? text.substring(0, limit) : text;
        store(index, new AlbumPage(page.item(), caption ? page.note() : cut, caption ? cut : page.caption()));
        broadcastChanges();
    }

    private void title(String text) {
        String cut = text.length() > MAX_TITLE ? text.substring(0, MAX_TITLE) : text;
        change(album -> {
            if (cut.isEmpty()) {
                album.remove(DataComponents.CUSTOM_NAME);
            } else {
                album.set(DataComponents.CUSTOM_NAME, Component.literal(cut));
            }
        });
        broadcastChanges();
    }

    /** Shift-click glues a print to the next free page, starting with the two that are open. */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (player.level().isClientSide() || !slot.getItem().has(PhotoMode.PRINT) && !CameraAlbums.is(slot.getItem())) {
            return ItemStack.EMPTY;
        }
        for (int step = 0; step < AlbumPage.MAX_PAGES; step++) {
            int index = (leftPage() + step) % AlbumPage.MAX_PAGES;
            if (glue(player, index, slot.getItem())) {
                slot.setChanged();
                openAt(index - index % 2);
                break;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        // Number keys swap with a hotbar slot without asking it, which would carry the open album away.
        if (input == ContainerInput.SWAP && button == albumSlot) {
            return;
        }
        super.clicked(slotIndex, button, input, player);
    }

    private static void sound(Player player, net.minecraft.sounds.SoundEvent sound) {
        player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 0.7F, 1.0F);
    }
}
