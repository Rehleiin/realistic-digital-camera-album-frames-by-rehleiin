package de.rehleiin.realcameraalbum.client;

import com.itsthejimjam.realcamera.PhotoMode;
import com.itsthejimjam.realcamera.client.print.PrintPhotos;
import com.itsthejimjam.realcamera.print.Print;
import de.rehleiin.realcameraalbum.AlbumMenu;
import de.rehleiin.realcameraalbum.AlbumPage;
import de.rehleiin.realcameraalbum.CameraAlbums;
import de.rehleiin.realcameraalbum.RealCameraAlbum;
import de.rehleiin.realcameraalbum.WritePagePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;

/** An open album: two pages with a photo and a note each, and the inventory to glue prints from. */
public class AlbumScreen extends AbstractContainerScreen<AlbumMenu> {
    private static final Identifier BACKGROUND = RealCameraAlbum.id("textures/gui/photo_album.png");
    private static final int TITLE_Y = -11;
    private static final int TITLE_WIDTH = 220;
    private static final int TITLE_COLOR = 0xFFFFF3D6;
    private static final int TITLE_HINT = 0xFFB8AC96;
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

    private static final int NONE = -1;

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
    /** The line under one photo while it is being changed. */
    private EditBox captionBox;
    private int captionPage = NONE;
    /** Changed lines under the photos that are not yet confirmed by the server, per side. */
    private final String[] sentCaptions = new String[2];
    /** The title of the album while it is being changed. */
    private EditBox titleBox;
    private String sentTitle;
    private int shownLeft = NONE;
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
        String typed = captionPage == NONE ? "" : captionBox.getValue();
        captionBox = new EditBox(font, 0, topPos + CAPTION_Y, PHOTO_WIDTH + 6, 9, Component.translatable("gui.realcamera_album.caption"));
        captionBox.setBordered(false);
        captionBox.setCentered(true);
        captionBox.setTextShadow(false);
        captionBox.setTextColor(INK);
        captionBox.setMaxLength(AlbumPage.MAX_CAPTION);
        captionBox.setVisible(false);
        captionBox.setResponder(text -> {
            String fitting = font.plainSubstrByWidth(text, PHOTO_WIDTH);
            if (!fitting.equals(text)) {
                captionBox.setValue(fitting);
            }
        });
        addRenderableWidget(captionBox);
        if (captionPage != NONE) {
            editCaption(captionPage % 2, typed);
        }
        String title = titleBox != null && titleBox.isVisible() ? titleBox.getValue() : null;
        titleBox = new EditBox(font, leftPos + (AlbumMenu.WIDTH - TITLE_WIDTH) / 2, titleY(), TITLE_WIDTH, 10,
                Component.translatable("gui.realcamera_album.title"));
        titleBox.setBordered(false);
        titleBox.setCentered(true);
        titleBox.setTextColor(TITLE_COLOR);
        titleBox.setMaxLength(AlbumMenu.MAX_TITLE);
        titleBox.setVisible(false);
        addRenderableWidget(titleBox);
        if (title != null) {
            editTitle(title);
        }
        shownLeft = menu.leftPage();
    }

    /** Above the book, or right at its edge where the window is too low for that. */
    private int titleY() {
        return Math.max(1, topPos + TITLE_Y);
    }

    private String albumTitle() {
        Component name = menu.album().get(DataComponents.CUSTOM_NAME);
        return sentTitle != null ? sentTitle : name == null ? "" : name.getString();
    }

    private void editTitle(String text) {
        titleBox.setValue(text);
        titleBox.setVisible(true);
        setFocused(titleBox);
    }

    private void saveTitle() {
        if (!titleBox.isVisible()) {
            return;
        }
        String text = titleBox.getValue().strip();
        if (!text.equals(albumTitle())) {
            ClientPlayNetworking.send(new WritePagePayload(menu.containerId, AlbumMenu.TITLE, false, text));
            sentTitle = text;
        }
        closeTitle();
    }

    private void closeTitle() {
        titleBox.setVisible(false);
        if (getFocused() == titleBox) {
            setFocused(null);
        }
    }

    private boolean overTitle(double x, double y) {
        return Math.abs(x - width / 2.0) <= TITLE_WIDTH / 2.0 && y >= titleY() - 1 && y < titleY() + 10;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (titleBox.isVisible() && !titleBox.isFocused()) {
            saveTitle();
        }
        if (captionPage != NONE && !captionBox.isFocused()) {
            saveCaption();
        }
        boolean turned = menu.leftPage() != shownLeft;
        if (turned) {
            saveCaption();
            sentCaptions[0] = null;
            sentCaptions[1] = null;
            saveNotes();
            unsaved[0] = null;
            unsaved[1] = null;
            shownLeft = menu.leftPage();
            setFocused(null);
        }
        for (int side = 0; side < 2; side++) {
            if (AlbumPage.at(menu.album(), shownLeft + side).caption().equals(sentCaptions[side])) {
                sentCaptions[side] = null;
            }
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

    /** Drops what was typed about a photo that is being taken out, or it would end up on the blank page. */
    private void forget(int side) {
        unsaved[side] = null;
        sentCaptions[side] = null;
        if (captionPage == shownLeft + side) {
            closeCaption();
        }
        setFocused(null);
    }

    private void saveNotes() {
        saveNote(0);
        saveNote(1);
    }

    private void saveNote(int side) {
        if (unsaved[side] != null) {
            ClientPlayNetworking.send(new WritePagePayload(menu.containerId, shownLeft + side, false, unsaved[side]));
        }
    }

    private static String usualCaption(Print print) {
        return print.by().isEmpty() ? "" : Component.translatable("gui.realcamera_album.taken", print.by(), print.day()).getString();
    }

    private String caption(int side, Print print) {
        String own = sentCaptions[side] != null ? sentCaptions[side] : AlbumPage.at(menu.album(), menu.leftPage() + side).caption();
        return own.isEmpty() ? usualCaption(print) : own;
    }

    private void editCaption(int side, String text) {
        captionPage = menu.leftPage() + side;
        captionBox.setX(leftPos + PAGE_X[side] + PHOTO_X - 3);
        captionBox.setValue(text);
        captionBox.setVisible(true);
        setFocused(captionBox);
    }

    private void saveCaption() {
        if (captionPage == NONE) {
            return;
        }
        AlbumPage page = AlbumPage.at(menu.album(), captionPage);
        String text = captionBox.getValue();
        if (page.print() != null && !text.equals(caption(captionPage % 2, page.print()))) {
            String own = text.equals(usualCaption(page.print())) ? "" : text;
            ClientPlayNetworking.send(new WritePagePayload(menu.containerId, captionPage, true, own));
            sentCaptions[captionPage % 2] = own;
        }
        closeCaption();
    }

    private void closeCaption() {
        captionPage = NONE;
        captionBox.setVisible(false);
        if (getFocused() == captionBox) {
            setFocused(null);
        }
    }

    @Override
    public void onClose() {
        saveTitle();
        saveCaption();
        saveNotes();
        super.onClose();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (enlarged != null) {
            enlarged = null;
            return true;
        }
        if (titleBox.isFocused()) {
            if (event.isEscape()) {
                closeTitle();
            } else if (event.isConfirmation()) {
                saveTitle();
            } else {
                titleBox.keyPressed(event);
            }
            return true;
        }
        if (captionBox.isFocused()) {
            if (event.isEscape()) {
                closeCaption();
            } else if (event.isConfirmation()) {
                saveCaption();
            } else {
                captionBox.keyPressed(event);
            }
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
        if (!titleBox.isVisible() && overTitle(event.x(), event.y())) {
            saveCaption();
            editTitle(albumTitle());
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
                forget(side);
                press(AlbumMenu.peelButton(page));
                return true;
            }
            if (print != null && page != captionPage && overCaption(side, event.x(), event.y())) {
                saveCaption();
                editCaption(side, caption(side, print));
                return true;
            }
            if (overPhoto(side, event.x(), event.y())) {
                if (print != null) {
                    enlarged = print;
                } else if (canGlue()) {
                    press(AlbumMenu.glueButton(page));
                }
                return true;
            }
        }
        setFocused(null);
        return super.mouseClicked(event, doubleClick);
    }

    private boolean canGlue() {
        return menu.getCarried().has(PhotoMode.PRINT) || CameraAlbums.is(menu.getCarried());
    }

    /** The book in the colour of its cover. */
    private Identifier background() {
        DyeColor cover = menu.album().get(RealCameraAlbum.COVER);
        return cover == null || cover == DyeColor.BROWN ? BACKGROUND
                : RealCameraAlbum.id("textures/gui/cover/" + cover.getSerializedName() + ".png");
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

    private boolean overCaption(int side, double x, double y) {
        return isHovering(PAGE_X[side] + PHOTO_X, CAPTION_Y, PHOTO_WIDTH, 8, x, y);
    }

    private boolean overPeel(int side, double x, double y) {
        return isHovering(PAGE_X[side] + PHOTO_X + PHOTO_WIDTH - PEEL_SIZE, PHOTO_Y, PEEL_SIZE, PEEL_SIZE, x, y);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        g.blit(RenderPipelines.GUI_TEXTURED, INVENTORY_LOCATION, leftPos + PANEL_X, topPos + PANEL_Y, 0.0F, PANEL_V,
                PANEL_WIDTH, PANEL_HEIGHT, PANEL_TEXTURE_SIZE, PANEL_TEXTURE_SIZE);
        g.blit(RenderPipelines.GUI_TEXTURED, background(), leftPos, topPos, 0.0F, 0.0F,
                AlbumMenu.WIDTH, BOOK_HEIGHT, TEXTURE_SIZE, TEXTURE_SIZE);
        for (int side = 0; side < 2; side++) {
            extractPage(g, side, mouseX, mouseY);
        }
        if (!titleBox.isVisible()) {
            boolean unnamed = albumTitle().isEmpty();
            Component title = unnamed ? Component.translatable("gui.realcamera_album.title") : Component.literal(albumTitle());
            g.centeredText(font, title, width / 2, titleY(), unnamed && !overTitle(mouseX, mouseY) ? TITLE_HINT : TITLE_COLOR);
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
            boolean ready = canGlue();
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
        if (page != captionPage) {
            String caption = font.plainSubstrByWidth(caption(side, print), PHOTO_WIDTH);
            g.text(font, caption, centre - font.width(caption) / 2, topPos + CAPTION_Y,
                    overCaption(side, mouseX, mouseY) ? HOVER_INK : FAINT_INK, false);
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
        // The title above the book is drawn with the background, so it can be clicked.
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
            int page = menu.leftPage() + side;
            boolean hasPhoto = AlbumPage.at(menu.album(), page).print() != null;
            if (hasPhoto && page != captionPage && overCaption(side, mouseX, mouseY)) {
                g.setTooltipForNextFrame(font, Component.translatable("gui.realcamera_album.caption"), mouseX, mouseY);
            }
            if (!hasPhoto || !overPhoto(side, mouseX, mouseY)) {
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
