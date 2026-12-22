package de.rehleiin.realcameraalbum;

import com.itsthejimjam.realcamera.PhotoMode;
import java.util.Optional;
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
        ItemStack album = standing == null ? album() : album().copy();
        AlbumPage.set(album, index, page);
        if (standing != null) {
            standing.setItem(album);
        }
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
            leftPage.set(target);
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
        if (index < 0 || index >= AlbumPage.MAX_PAGES || !album().is(RealCameraAlbum.PHOTO_ALBUM)) {
            return;
        }
        AlbumPage page = AlbumPage.at(album(), index);
        int limit = caption ? AlbumPage.MAX_CAPTION : AlbumPage.MAX_NOTE;
        String cut = text.length() > limit ? text.substring(0, limit) : text;
        store(index, new AlbumPage(page.item(), caption ? page.note() : cut, caption ? cut : page.caption()));
        broadcastChanges();
    }

    /** Shift-click glues a print to the next free page, starting with the two that are open. */
    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        Slot slot = slots.get(slotIndex);
        if (player.level().isClientSide() || !slot.getItem().has(PhotoMode.PRINT)) {
            return ItemStack.EMPTY;
        }
        for (int step = 0; step < AlbumPage.MAX_PAGES; step++) {
            int index = (leftPage() + step) % AlbumPage.MAX_PAGES;
            if (glue(player, index, slot.getItem())) {
                slot.setChanged();
                leftPage.set(index - index % 2);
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
