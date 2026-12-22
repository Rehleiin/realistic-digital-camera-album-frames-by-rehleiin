package de.rehleiin.realcameraalbum.client;

import com.itsthejimjam.realcamera.PhotoMode;
import com.itsthejimjam.realcamera.client.print.PrintPhotos;
import com.itsthejimjam.realcamera.print.Print;
import de.rehleiin.realcameraalbum.AlbumMenu;
import de.rehleiin.realcameraalbum.AlbumPage;
import de.rehleiin.realcameraalbum.RealCameraAlbum;
import de.rehleiin.realcameraalbum.WriteNotePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** An open album: two pages with a photo and a note each, and the inventory to glue prints from. */
public class AlbumScreen extends AbstractContainerScreen<AlbumMenu> {
    private static final Identifier BACKGROUND = RealCameraAlbum.id("textures/gui/photo_album.png");
    private static final int BOOK_HEIGHT = 158;
    private static final int TEXTURE_SIZE = 512;
    /** The slots of the normal inventory, so they always look like the active resource pack. */
    private static final int PANEL_X = AlbumMenu.INVENTORY_X - 8;
    private static final int PANEL_WIDTH = 176;
    private static final int PANEL_V = 78;
    private static final int PANEL_HEIGHT = 88;
    private static final int PANEL_Y = AlbumMenu.INVENTORY_Y - 84 + PANEL_V;
    private static final int PANEL_TEXTURE_SIZE = 256;
    private static final Identifier[] ARROWS = {
            Identifier.withDefaultNamespace("widget/page_backward"),
            Identifier.withDefaultNamespace("widget/page_forward")};
    private static final Identifier[] ARROWS_HOVERED = {
            Identifier.withDefaultNamespace("widget/page_backward_highlighted"),
            Identifier.withDefaultNamespace("widget/page_forward_highlighted")};
    private static final int ARROW_WIDTH = 23;
    private static final int ARROW_HEIGHT = 13;
    private static final int ARROW_Y = 133;

    private static final int PAGE_WIDTH = 132;
    private static final int[] PAGE_X = {11, 149};
    private static final int PHOTO_X = 6;
    private static final int PHOTO_Y = 12;
    private static final int PHOTO_WIDTH = 120;
    private static final int PHOTO_HEIGHT = 80;
    private static final int CAPTION_Y = 96;
    private static final int NOTE_Y = 107;
    private static final int NOTE_HEIGHT = 29;
    private static final int NUMBER_Y = 139;

    private static final int INK = 0xFF4E3322;
    private static final int FAINT_INK = 0xFF9A7B58;
    private static final int HOVER_INK = 0xFFB0602A;
    private static final int PEEL_SIZE = 11;
    private static final int PAPER = 0xFFFFFDF6;
    /** Colours of the paper tape that holds the photos: rose, sage, honey, sky. */
    private static final int[] TAPE = {0xE0E6B0A4, 0xE0B4C49E, 0xE0E9CB8E, 0xE0A8C4CE};

    private final MultiLineEditBox[] notes = new MultiLineEditBox[2];
    /** Text typed but not yet confirmed by the server, per side. */
    private final String[] unsaved = new String[2];
    private int shownLeft = -1;
    private Print enlarged;

    public AlbumScreen(AlbumMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, AlbumMenu.WIDTH, AlbumMenu.HEIGHT);
    }

    @Override
    protected void init() {
        super.init();
        for (int side = 0; side < 2; side++) {
            int index = side;
            notes[side] = MultiLineEditBox.builder()
                    .setX(leftPos + PAGE_X[side] + PHOTO_X - 4)
                    .setY(topPos + NOTE_Y - 4)
                    .setTextColor(INK)
                    .setTextShadow(false)
                    .setCursorColor(INK)
                    .setShowBackground(false)
                    .setShowDecorations(false)
                    .build(font, PHOTO_WIDTH + 8, NOTE_HEIGHT + 4, Component.translatable("gui.realcamera_album.note"));
            notes[side].setCharacterLimit(AlbumPage.MAX_NOTE);
            notes[side].setLineLimit(3);
            notes[side].setValue(unsaved[side] != null ? unsaved[side] : AlbumPage.at(menu.album(), menu.leftPage() + side).note(), true);
            notes[side].setValueListener(text -> unsaved[index] = text);
            addRenderableWidget(notes[side]);
        }
        shownLeft = menu.leftPage();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        boolean turned = menu.leftPage() != shownLeft;
        if (turned) {
            saveNotes();
            unsaved[0] = null;
            unsaved[1] = null;
            shownLeft = menu.leftPage();
            setFocused(null);
        }
        for (int side = 0; side < 2; side++) {
            String saved = AlbumPage.at(menu.album(), shownLeft + side).note();
            if (saved.equals(unsaved[side])) {
                unsaved[side] = null;
            } else if (unsaved[side] == null && !notes[side].getValue().equals(saved)) {
                showNote(side, saved);
            } else if (unsaved[side] != null && !notes[side].isFocused()) {
                saveNote(side);
            }
        }
    }

    private void showNote(int side, String text) {
        notes[side].setValue(text, true);
        unsaved[side] = null;
    }

    private void saveNotes() {
        saveNote(0);
        saveNote(1);
    }

    private void saveNote(int side) {
        if (unsaved[side] != null) {
            ClientPlayNetworking.send(new WriteNotePayload(menu.containerId, shownLeft + side, unsaved[side]));
        }
    }

    @Override
    public void onClose() {
        saveNotes();
        super.onClose();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (enlarged != null) {
            enlarged = null;
            return true;
        }
        for (MultiLineEditBox note : notes) {
            if (note.isFocused()) {
                if (event.isEscape()) {
                    setFocused(null);
                } else {
                    note.keyPressed(event);
                }
                // The inventory key must type a letter here instead of closing the album.
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (enlarged != null) {
            enlarged = null;
            return true;
        }
        for (int button : new int[]{AlbumMenu.BACK, AlbumMenu.FORWARD}) {
            if (canTurn(button) && overArrow(button, event.x(), event.y())) {
                press(button);
                return true;
            }
        }
        for (int side = 0; side < 2; side++) {
            int page = shownLeft + side;
            Print print = AlbumPage.at(menu.album(), page).print();
            if (print != null && overPeel(side, event.x(), event.y())) {
                press(AlbumMenu.peelButton(page));
                return true;
            }
            if (overPhoto(side, event.x(), event.y())) {
                if (print != null) {
                    enlarged = print;
                } else if (menu.getCarried().has(PhotoMode.PRINT)) {
                    press(AlbumMenu.glueButton(page));
                }
                return true;
            }
        }
        setFocused(null);
        return super.mouseClicked(event, doubleClick);
    }

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    private boolean canTurn(int button) {
        return button == AlbumMenu.BACK ? shownLeft > 0 : shownLeft + 2 < AlbumPage.MAX_PAGES;
    }

    private boolean overArrow(int button, double x, double y) {
        return isHovering(arrowX(button), ARROW_Y, ARROW_WIDTH, ARROW_HEIGHT, x, y);
    }

    private static int arrowX(int button) {
        return button == AlbumMenu.BACK ? PAGE_X[0] + 4 : PAGE_X[1] + PAGE_WIDTH - 4 - ARROW_WIDTH;
    }

    private boolean overPhoto(int side, double x, double y) {
        return isHovering(PAGE_X[side] + PHOTO_X, PHOTO_Y, PHOTO_WIDTH, PHOTO_HEIGHT, x, y);
    }

    private boolean overPeel(int side, double x, double y) {
        return isHovering(PAGE_X[side] + PHOTO_X + PHOTO_WIDTH - PEEL_SIZE, PHOTO_Y, PEEL_SIZE, PEEL_SIZE, x, y);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        g.blit(RenderPipelines.GUI_TEXTURED, INVENTORY_LOCATION, leftPos + PANEL_X, topPos + PANEL_Y, 0.0F, PANEL_V,
                PANEL_WIDTH, PANEL_HEIGHT, PANEL_TEXTURE_SIZE, PANEL_TEXTURE_SIZE);
        g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0.0F, 0.0F,
                AlbumMenu.WIDTH, BOOK_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
        for (int side = 0; side < 2; side++) {
            extractPage(g, side, mouseX, mouseY);
        }
        extractArrow(g, AlbumMenu.BACK, mouseX, mouseY);
        extractArrow(g, AlbumMenu.FORWARD, mouseX, mouseY);
    }

    private void extractArrow(GuiGraphicsExtractor g, int button, int mouseX, int mouseY) {
        if (canTurn(button)) {
            Identifier arrow = (overArrow(button, mouseX, mouseY) ? ARROWS_HOVERED : ARROWS)[button];
            g.blitSprite(RenderPipelines.GUI_TEXTURED, arrow, leftPos + arrowX(button), topPos + ARROW_Y, ARROW_WIDTH, ARROW_HEIGHT);
        }
    }

    private void extractPage(GuiGraphicsExtractor g, int side, int mouseX, int mouseY) {
        int x = leftPos + PAGE_X[side] + PHOTO_X;
        int y = topPos + PHOTO_Y;
        int centre = leftPos + PAGE_X[side] + PAGE_WIDTH / 2;
        String number = Integer.toString(menu.leftPage() + side + 1);
        g.text(font, number, centre - font.width(number) / 2, topPos + NUMBER_Y, FAINT_INK, false);

        if (notes[side].getValue().isEmpty() && !notes[side].isFocused()) {
            g.text(font, Component.translatable("gui.realcamera_album.note"), x, topPos + NOTE_Y, FAINT_INK, false);
        }

        Print print = AlbumPage.at(menu.album(), menu.leftPage() + side).print();
        if (print == null) {
            boolean ready = menu.getCarried().has(PhotoMode.PRINT);
            int line = ready && overPhoto(side, mouseX, mouseY) ? HOVER_INK : FAINT_INK;
            extractDashes(g, x, y, PHOTO_WIDTH, PHOTO_HEIGHT, line);
            Component hint = Component.translatable("gui.realcamera_album.empty");
            g.text(font, hint, centre - font.width(hint) / 2, y + PHOTO_HEIGHT / 2 - 4, line, false);
            return;
        }
        int[] size = fit(print, PHOTO_WIDTH - 10, PHOTO_HEIGHT - 10);
        int px = x + (PHOTO_WIDTH - size[0]) / 2;
        int py = y + (PHOTO_HEIGHT - size[1]) / 2 + 1;
        int page = menu.leftPage() + side;
        g.pose().pushMatrix();
        g.pose().rotateAbout(tilt(page), centre, y + PHOTO_HEIGHT / 2.0F);
        g.fill(px - 2, py - 1, px + size[0] + 4, py + size[1] + 5, 0x28503018);
        g.fill(px - 3, py - 3, px + size[0] + 3, py + size[1] + 3, PAPER);
        extractPhoto(g, print, px, py, size[0], size[1]);
        extractTape(g, centre, py - 7, TAPE[page % TAPE.length]);
        g.pose().popMatrix();
        if (!print.by().isEmpty()) {
            Component caption = Component.translatable("gui.realcamera_album.taken", print.by(), print.day());
            g.text(font, caption, centre - font.width(caption) / 2, topPos + CAPTION_Y, FAINT_INK, false);
        }
    }

    private static void extractPhoto(GuiGraphicsExtractor g, Print print, int x, int y, int width, int height) {
        Identifier photo = PrintPhotos.texture(print.photo());
        if (photo == null) {
            g.fill(x, y, x + width, y + height, 0xFF2A2A2A);
        } else {
            g.blit(RenderPipelines.GUI_TEXTURED, photo, x, y, 0.0F, 0.0F, width, height, width, height);
        }
    }

    private static int[] fit(Print print, int width, int height) {
        float scale = Math.min((float) width / print.pixelW(), (float) height / print.pixelH());
        return new int[]{Math.max(1, Math.round(print.pixelW() * scale)), Math.max(1, Math.round(print.pixelH() * scale))};
    }

    private static void extractDashes(GuiGraphicsExtractor g, int x, int y, int width, int height, int color) {
        for (int i = 0; i < width; i += 6) {
            int end = Math.min(x + i + 3, x + width);
            g.fill(x + i, y, end, y + 1, color);
            g.fill(x + i, y + height - 1, end, y + height, color);
        }
        for (int i = 0; i < height; i += 6) {
            int end = Math.min(y + i + 3, y + height);
            g.fill(x, y + i, x + 1, end, color);
            g.fill(x + width - 1, y + i, x + width, end, color);
        }
    }

    /** Glued by hand, so no photo sits perfectly straight, but always the same way on its page. */
    private static float tilt(int page) {
        return ((page * 7 + 3) % 5 - 2) * 0.009F;
    }

    private static void extractTape(GuiGraphicsExtractor g, int centre, int y, int color) {
        int left = centre - 15;
        int right = centre + 15;
        g.fill(left, y, right, y + 8, color);
        for (int stripe = left + 3; stripe < right - 2; stripe += 4) {
            g.fill(stripe, y, stripe + 1, y + 8, 0x40FFFFFF);
        }
        for (int row = 0; row < 8; row += 2) {
            g.fill(left - 1, y + row, left, y + row + 1, color);
            g.fill(right, y + row, right + 1, y + row + 1, color);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        // The pages speak for themselves; the name of the album is on its item.
    }

    @Override
    protected void extractSlot(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY) {
        super.extractSlot(g, slot, mouseX, mouseY);
        if (menu.isAlbumSlot(slot)) {
            g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0x80808080);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        if (enlarged != null) {
            super.extractRenderState(g, -1, -1, partialTick);
            extractEnlarged(g);
            return;
        }
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        for (int side = 0; side < 2; side++) {
            if (AlbumPage.at(menu.album(), menu.leftPage() + side).print() == null || !overPhoto(side, mouseX, mouseY)) {
                continue;
            }
            int x = leftPos + PAGE_X[side] + PHOTO_X + PHOTO_WIDTH - PEEL_SIZE;
            int y = topPos + PHOTO_Y;
            boolean hot = overPeel(side, mouseX, mouseY);
            g.fill(x, y, x + PEEL_SIZE, y + PEEL_SIZE, hot ? HOVER_INK : INK);
            g.text(font, "x", x + 3, y + 1, 0xFFFFFFFF, false);
            g.setTooltipForNextFrame(font, Component.translatable(
                    hot ? "gui.realcamera_album.peel" : "gui.realcamera_album.enlarge"), mouseX, mouseY);
        }
    }

    private void extractEnlarged(GuiGraphicsExtractor g) {
        g.nextStratum();
        g.fill(0, 0, width, height, 0xE0000000);
        int[] size = fit(enlarged, width - 24, height - 24);
        extractPhoto(g, enlarged, (width - size[0]) / 2, (height - size[1]) / 2, size[0], size[1]);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top) {
        // Prints dropped next to the narrow inventory panel would otherwise be thrown away by accident.
        return mouseX < left || mouseY < top || mouseX >= left + imageWidth || mouseY >= top + imageHeight;
    }
}
