package de.rehleiin.realcameraalbum.client;

import com.itsthejimjam.realcamera.client.print.PrintPhotos;
import com.itsthejimjam.realcamera.print.Print;
import de.rehleiin.realcameraalbum.AdjustFramePayload;
import de.rehleiin.realcameraalbum.Cutout;
import de.rehleiin.realcameraalbum.PhotoFrames;
import de.rehleiin.realcameraalbum.StandingEntity;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Chooses the part of its photo that a standing frame shows: the whole photo on the left, the frame on the right. */
public class FrameScreen extends Screen {
    private enum Shape {
        ORIGINAL(0.0F), SQUARE(1.0F), PORTRAIT(2.0F / 3.0F), LANDSCAPE(3.0F / 2.0F), WIDE(16.0F / 9.0F);

        private final float shape;

        Shape(float shape) {
            this.shape = shape;
        }

        private Component label() {
            return Component.translatable("gui.realcamera_album.frame." + name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    private static final int BUTTON_WIDTH = 62;
    private static final int BUTTON_HEIGHT = 20;
    private static final int GAP = 4;
    private static final int ROW = Shape.values().length * (BUTTON_WIDTH + GAP) - GAP;
    /** Room for the title above the photo, and for the hint and two rows of buttons below it. */
    private static final int ABOVE = 24;
    private static final int BELOW = 70;
    private static final int BORDER = 2;
    private static final int FRAME_SIZE = 92;
    private static final int FRAME_GAP = 16;
    private static final int FRAME_EDGE = 5;
    private static final int TILE = 16;
    private static final int DIM = 0x90100C0A;
    private static final float ZOOM_STEP = 1.1F;
    private static final int PAPER = 0xFFFFFDF6;
    private static final int SHADE = 0xA0000000;

    private final StandingEntity frame;
    private final Print print;
    private Cutout cutout;
    private int turn;
    private boolean dragging;
    private int photoX;
    private int photoY;
    private int photoWidth;
    private int photoHeight;

    public FrameScreen(StandingEntity frame) {
        super(Component.translatable("gui.realcamera_album.frame"));
        this.frame = frame;
        this.print = frame.print();
        this.cutout = frame.cutout();
        this.turn = frame.turn();
    }

    @Override
    protected void init() {
        int room = ROW - FRAME_SIZE - FRAME_GAP;
        float scale = Math.min((float) room / print.pixelW(), (float) (height - ABOVE - BELOW) / print.pixelH());
        photoWidth = Math.max(1, Math.round(print.pixelW() * scale));
        photoHeight = Math.max(1, Math.round(print.pixelH() * scale));
        photoX = (width - ROW) / 2 + (room - photoWidth) / 2;
        photoY = ABOVE + (height - ABOVE - BELOW - photoHeight) / 2;

        int left = (width - ROW) / 2;
        int y = height - 2 * (BUTTON_HEIGHT + GAP);
        for (Shape shape : Shape.values()) {
            button(shape.label(), left + shape.ordinal() * (BUTTON_WIDTH + GAP), y, BUTTON_WIDTH,
                    () -> change(cutout.withShape(shape.shape)));
        }
        y += BUTTON_HEIGHT + GAP;
        int third = (ROW - 2 * GAP) / 3;
        button(Component.translatable("gui.realcamera_album.frame.turn_left"), left, y, third, () -> turn(-1));
        button(Component.translatable("gui.realcamera_album.frame.turn_right"), left + third + GAP, y, third, () -> turn(1));
        button(Component.translatable("gui.done"), left + 2 * (third + GAP), y, third, this::onClose);
    }

    private void button(Component label, int x, int y, int width, Runnable action) {
        addRenderableWidget(Button.builder(label, button -> action.run()).bounds(x, y, width, BUTTON_HEIGHT).build());
    }

    private void change(Cutout changed) {
        cutout = changed;
        send();
    }

    private void turn(int step) {
        turn = Math.floorMod(turn + step, StandingEntity.TURNS);
        send();
    }

    private void send() {
        ClientPlayNetworking.send(new AdjustFramePayload(frame.getId(), cutout, turn));
    }

    @Override
    public void tick() {
        if (frame.isRemoved()) {
            onClose();
        }
    }

    private boolean overPhoto(double x, double y) {
        return x >= photoX && y >= photoY && x < photoX + photoWidth && y < photoY + photoHeight;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (overPhoto(event.x(), event.y())) {
            dragging = true;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double byX, double byY) {
        if (dragging) {
            cutout = cutout.moved(print, (float) byX / photoWidth, (float) byY / photoHeight);
            return true;
        }
        return super.mouseDragged(event, byX, byY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging) {
            dragging = false;
            send();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (scrollY != 0.0) {
            change(cutout.withZoom(scrollY > 0.0 ? cutout.zoom() * ZOOM_STEP : cutout.zoom() / ZOOM_STEP));
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, DIM);
        Cutout.Area area = cutout.area(print);
        extractFrame(g, area);
        g.fill(photoX - BORDER, photoY - BORDER, photoX + photoWidth + BORDER, photoY + photoHeight + BORDER, PAPER);
        Identifier photo = PrintPhotos.texture(print.photo());
        if (photo == null) {
            g.fill(photoX, photoY, photoX + photoWidth, photoY + photoHeight, 0xFF2A2A2A);
        } else {
            g.blit(RenderPipelines.GUI_TEXTURED, photo, photoX, photoY, 0.0F, 0.0F, photoWidth, photoHeight, photoWidth, photoHeight);
        }
        int left = photoX + Math.round(area.left() * photoWidth);
        int right = photoX + Math.round(area.right() * photoWidth);
        int top = photoY + Math.round(area.top() * photoHeight);
        int bottom = photoY + Math.round(area.bottom() * photoHeight);
        g.fill(photoX, photoY, photoX + photoWidth, top, SHADE);
        g.fill(photoX, bottom, photoX + photoWidth, photoY + photoHeight, SHADE);
        g.fill(photoX, top, left, bottom, SHADE);
        g.fill(right, top, photoX + photoWidth, bottom, SHADE);
        g.outline(left, top, right - left, bottom - top, PAPER);
    }

    /** The frame as it will stand there. */
    private void extractFrame(GuiGraphicsExtractor g, Cutout.Area area) {
        float scale = FRAME_SIZE / Math.max(cutout.width(print), cutout.height(print));
        int w = Math.round(cutout.width(print) * scale);
        int h = Math.round(cutout.height(print) * scale);
        int x = (width + ROW - FRAME_SIZE - w) / 2;
        int y = ABOVE + (height - ABOVE - BELOW - h) / 2;
        Identifier wood = PhotoFrames.texture(PhotoFrames.materialOf(print.frame()));
        for (int tileY = 0; tileY < h; tileY += TILE) {
            for (int tileX = 0; tileX < w; tileX += TILE) {
                g.blit(RenderPipelines.GUI_TEXTURED, wood, x + tileX, y + tileY, 0.0F, 0.0F,
                        Math.min(TILE, w - tileX), Math.min(TILE, h - tileY), TILE, TILE);
            }
        }
        Identifier photo = PrintPhotos.texture(print.photo());
        if (photo != null) {
            g.blit(photo, x + FRAME_EDGE, y + FRAME_EDGE, x + w - FRAME_EDGE, y + h - FRAME_EDGE,
                    area.left(), area.right(), area.top(), area.bottom());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.centeredText(font, title, width / 2, 8, 0xFFFFFFFF);
        g.centeredText(font, Component.translatable("gui.realcamera_album.frame.hint"), width / 2,
                height - BELOW + 6, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
