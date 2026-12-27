package de.rehleiin.realcameraalbum.client;

import com.itsthejimjam.realcamera.print.Print;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import de.rehleiin.realcameraalbum.RealCameraAlbum;
import de.rehleiin.realcameraalbum.client.RaisedFrameRenderer.Painter;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.DyeColor;

/**
 * Draws an album that lies in the world. Lengths are texture pixels of the book, x grows to the reader's left,
 * z away from the reader and y up.
 */
final class AlbumPainter {
    private static final Identifier BROWN = RealCameraAlbum.id("textures/item/photo_album_book.png");
    private static final Identifier GREEN = RealCameraAlbum.id("textures/entity/book_green.png");
    private static final Identifier BLUE = RealCameraAlbum.id("textures/entity/book_blue.png");
    private static final float ALBUM_SCALE = 0.75F / 16.0F;
    private static final float WIDTH = 10.0F;
    private static final float DEPTH = 14.0F;
    /** Where the parts of a book are in its texture: x, y, width, height. */
    private static final Uv FRONT = new Uv(0, 0, 10, 14);
    private static final Uv BACK = new Uv(10, 0, 10, 14);
    private static final Uv EDGE = new Uv(9, 0, 1, 14);
    private static final Uv PAPER_EDGE = new Uv(20, 0, 4, 14);
    private static final Uv SPINE = new Uv(20, 16, 4, 14);
    private static final Uv SPINE_END = new Uv(11, 1, 1, 2);
    private static final Uv RIBBON = new Uv(24, 0, 1, 5);
    private static final Uv PAGE = new Uv(0, 16, 10, 14);
    /** A piece of a blank page. */
    private static final Uv LABEL = new Uv(2, 18, 6, 2);
    private static final float TEXTURE = 32.0F;
    private static final float LABEL_X = -0.3F;
    private static final float LABEL_Z = -4.95F;
    private static final float LABEL_WIDTH = 7.8F;
    private static final float LABEL_HEIGHT = 2.9F;
    /** Sizes of the letters of a short title and of the longest one. */
    private static final float LETTERS = 0.2F;
    private static final float SMALLEST_LETTERS = 0.05F;
    private static final int INK = 0xFF4E3322;
    private static final int GLOWING_INK = 0xFFB0602A;

    private final PoseStack pose;
    private final SubmitNodeCollector out;
    private final int light;
    private final StandingRenderer.State state;

    private AlbumPainter(StandingRenderer.State state, PoseStack pose, SubmitNodeCollector out) {
        this.pose = pose;
        this.out = out;
        this.light = state.lightCoords;
        this.state = state;
    }

    /** The texture of a book in the world and in the hand. */
    private static Identifier texture(DyeColor cover) {
        return cover == null || cover == DyeColor.BROWN ? BROWN
                : RealCameraAlbum.id("textures/item/cover/" + cover.getSerializedName() + "_book.png");
    }

    static void draw(StandingRenderer.State state, PoseStack pose, SubmitNodeCollector out) {
        AlbumPainter painter = new AlbumPainter(state, pose, out);
        List<Print> photos = state.prints;
        switch (state.album) {
            case STACK -> {
                painter.at(0.0F, 0.0F, 0.0F, -14.0F, 0.8F / 16.0F, () -> painter.closed(GREEN, 3.0F));
                painter.at(0.3F, 2.4F, -0.2F, 9.0F, 0.75F / 16.0F, () -> painter.closed(BLUE, 3.0F));
                painter.at(-0.2F, 4.65F, 0.1F, -5.0F, 0.7F / 16.0F, () -> painter.album(photos));
            }
            case CLOSED -> painter.at(0.0F, 0.0F, 0.0F, 0.0F, ALBUM_SCALE, () -> painter.album(photos));
            case OPEN -> painter.at(0.0F, 0.0F, 0.0F, 0.0F, ALBUM_SCALE, () -> painter.open(photos));
        }
    }

    /** @param x and y and z in pixels of a block */
    private void at(float x, float y, float z, float turn, float scale, Runnable book) {
        pose.pushPose();
        pose.translate(x / 16.0F, y / 16.0F, z / 16.0F);
        pose.rotate(Axis.YP.rotationDegrees(turn));
        pose.scale(scale, scale, scale);
        book.run();
        pose.popPose();
    }

    private void album(List<Print> photos) {
        closed(texture(state.cover), 4.0F);
        if (state.title != null) {
            title(state.title);
        }
        if (!photos.isEmpty() && photos.getFirst() != null) {
            // The window on the cover starts 2 pixels from the spine and 4 from the top.
            photo(photos.getFirst(), 3.0F, -3.0F, -2.0F, 3.0F, 4.02F, true);
        }
    }

    /** A paper label below the window on the cover, with the title as large as it fits. */
    private void title(Component title) {
        int labelLight = state.glows ? LightCoordsUtil.FULL_BRIGHT : light;
        out.submitCustomGeometry(pose, RenderTypes.entitySolid(BROWN), (p, b) ->
                new Box(StandingRenderer.painter(p, b, labelLight), labelLight)
                        .top(LABEL_X - LABEL_WIDTH / 2.0F, LABEL_X + LABEL_WIDTH / 2.0F, 4.02F,
                                LABEL_Z - LABEL_HEIGHT / 2.0F, LABEL_Z + LABEL_HEIGHT / 2.0F, LABEL));
        Font font = Minecraft.getInstance().font;
        float room = LABEL_WIDTH - 0.6F;
        float scale = LETTERS;
        List<FormattedCharSequence> lines = font.split(title, (int) (room / scale));
        while (lines.size() * font.lineHeight * scale > LABEL_HEIGHT && scale > SMALLEST_LETTERS) {
            scale *= 0.95F;
            lines = font.split(title, (int) (room / scale));
        }
        pose.pushPose();
        pose.translate(LABEL_X, 4.04F, LABEL_Z);
        pose.rotate(Axis.YP.rotationDegrees(180.0F));
        pose.rotate(Axis.XP.rotationDegrees(90.0F));
        pose.scale(scale, scale, scale);
        float y = (1.0F - lines.size() * font.lineHeight) / 2.0F;
        for (FormattedCharSequence line : lines) {
            out.submitText(pose, -font.width(line) / 2.0F, y, line, false, Font.DisplayMode.POLYGON_OFFSET, labelLight,
                    state.glows ? GLOWING_INK : INK, 0, 0);
            y += font.lineHeight;
        }
        pose.popPose();
    }

    private void closed(Identifier texture, float height) {
        float x = WIDTH / 2.0F;
        float z = DEPTH / 2.0F;
        out.submitCustomGeometry(pose, RenderTypes.entitySolid(texture), (p, b) -> {
            Box box = new Box(StandingRenderer.painter(p, b, light), light);
            box.draw(-x, x, 0.0F, 1.0F, -z, z, BACK, BACK, EDGE);
            box.draw(-x, x, height - 1.0F, height, -z, z, FRONT, BACK, EDGE);
            box.sides(-x + 0.5F, x - 1.0F, 1.0F, height - 1.0F, -z + 0.5F, z - 0.5F, PAPER_EDGE);
            box.spine(x - 1.0F, x, 1.0F, height - 1.0F, -z, z);
            // The ribbon hangs out between the pages.
            box.front(-2.5F, -1.5F, 0.02F, height / 2.0F, -z - 0.05F, RIBBON);
        });
    }

    private void open(List<Print> photos) {
        float z = DEPTH / 2.0F;
        float pages = 2.0F;
        out.submitCustomGeometry(pose, RenderTypes.entitySolid(texture(state.cover)), (p, b) -> {
            Box box = new Box(StandingRenderer.painter(p, b, light), light);
            box.draw(0.0F, WIDTH, 0.0F, 0.75F, -z, z, BACK, BACK, EDGE);
            box.draw(-WIDTH, 0.0F, 0.0F, 0.75F, -z, z, BACK, BACK, EDGE);
            box.draw(0.15F, WIDTH - 0.6F, 0.75F, pages, -z + 0.6F, z - 0.6F, PAGE, PAGE, PAPER_EDGE);
            box.draw(-WIDTH + 0.6F, -0.15F, 0.75F, pages, -z + 0.6F, z - 0.6F, PAGE, PAGE, PAPER_EDGE);
            box.draw(-0.15F, 0.15F, 0.75F, pages - 0.4F, -z + 0.6F, z - 0.6F, SPINE, SPINE, SPINE);
            box.top(-1.3F, -0.8F, pages + 0.02F, -z - 0.4F, z - 0.6F, RIBBON);
            box.front(-1.3F, -0.8F, 0.02F, pages + 0.02F, -z - 0.4F, RIBBON);
        });
        for (int i = 0; i < photos.size(); i++) {
            float middle = i == 0 ? 4.8F : -5.0F;
            if (photos.get(i) == null) {
                continue;
            }
            photo(photos.get(i), middle + 3.7F, middle - 3.7F, -1.6F, 5.2F, pages + 0.04F, false);
        }
    }

    /** Lays a photo into the given space, either filling it or as a whole. */
    private void photo(Print print, float left, float right, float near, float far, float y, boolean fill) {
        float shape = (float) print.pixelW() / print.pixelH();
        float space = (left - right) / (far - near);
        float narrower = Math.min(1.0F, shape / space);
        float flatter = Math.min(1.0F, space / shape);
        float cutU = fill ? (1.0F - flatter) / 2.0F : 0.0F;
        float cutV = fill ? (1.0F - narrower) / 2.0F : 0.0F;
        float x = (left + right) / 2.0F;
        float z = (near + far) / 2.0F;
        float halfX = (left - right) / 2.0F * (fill ? 1.0F : narrower);
        float halfZ = (far - near) / 2.0F * (fill ? 1.0F : flatter);
        out.submitCustomGeometry(pose, StandingRenderer.photo(print), (p, b) ->
                new Box(StandingRenderer.painter(p, b, light), light).flat(x - halfX, x + halfX, y, z - halfZ, z + halfZ,
                        cutU, 1.0F - cutU, cutV, 1.0F - cutV));
    }

    private record Uv(float x, float y, float width, float height) {
    }

    private record Box(Painter painter, int light) {
        void draw(float x0, float x1, float y0, float y1, float z0, float z1, Uv top, Uv bottom, Uv side) {
            top(x0, x1, y1, z0, z1, top);
            quad(x1, y0, z1, x0, y0, z1, x0, y0, z0, x1, y0, z0, bottom, false, 0, -1, 0);
            sides(x0, x1, y0, y1, z0, z1, side);
        }

        /** The long side of the texture runs along all four sides. */
        void sides(float x0, float x1, float y0, float y1, float z0, float z1, Uv uv) {
            front(x0, x1, y0, y1, z0, uv, true);
            quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, uv, true, 0, 0, 1);
            quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, uv, true, -1, 0, 0);
            quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, uv, true, 1, 0, 0);
        }

        /** The back of the book, with plain leather at its two ends. */
        void spine(float x0, float x1, float y0, float y1, float z0, float z1) {
            quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, SPINE, true, 1, 0, 0);
            front(x0, x1, y0, y1, z0, SPINE_END);
            quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, SPINE_END, false, 0, 0, 1);
        }

        void front(float x0, float x1, float y0, float y1, float z, Uv uv) {
            front(x0, x1, y0, y1, z, uv, false);
        }

        private void front(float x0, float x1, float y0, float y1, float z, Uv uv, boolean lying) {
            quad(x1, y0, z, x0, y0, z, x0, y1, z, x1, y1, z, uv, lying, 0, 0, -1);
        }

        void top(float x0, float x1, float y, float z0, float z1, Uv uv) {
            flat(x0, x1, y, z0, z1, uv.x / TEXTURE, (uv.x + uv.width) / TEXTURE, uv.y / TEXTURE, (uv.y + uv.height) / TEXTURE);
        }

        void flat(float x0, float x1, float y, float z0, float z1, float u0, float u1, float v0, float v1) {
            painter.put(x1, y, z0, u0, v1, 0.0F, 1.0F, 0.0F, light);
            painter.put(x0, y, z0, u1, v1, 0.0F, 1.0F, 0.0F, light);
            painter.put(x0, y, z1, u1, v0, 0.0F, 1.0F, 0.0F, light);
            painter.put(x1, y, z1, u0, v0, 0.0F, 1.0F, 0.0F, light);
        }

        /** Lower left, lower right, upper right and upper left corner as seen from outside. */
        private void quad(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
                float dx, float dy, float dz, Uv uv, boolean lying, float nx, float ny, float nz) {
            float u0 = uv.x / TEXTURE;
            float u1 = (uv.x + uv.width) / TEXTURE;
            float v0 = uv.y / TEXTURE;
            float v1 = (uv.y + uv.height) / TEXTURE;
            painter.put(ax, ay, az, lying ? u1 : u0, lying ? v0 : v1, nx, ny, nz, light);
            painter.put(bx, by, bz, u1, v1, nx, ny, nz, light);
            painter.put(cx, cy, cz, lying ? u0 : u1, lying ? v1 : v0, nx, ny, nz, light);
            painter.put(dx, dy, dz, u0, v0, nx, ny, nz, light);
        }
    }
}
