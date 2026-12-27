package de.rehleiin.realcameraalbum.client;

import com.itsthejimjam.realcamera.PhotoMode;
import com.itsthejimjam.realcamera.print.Print;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import de.rehleiin.realcameraalbum.PhotoFrames;
import de.rehleiin.realcameraalbum.mixin.PrintRenderStateAccessor;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * Draws a hanging print inside a raised frame of any size, with the block textures of the active resource pack.
 * As in the camera mod, x grows to the viewer's left, y up, and the front looks along -z.
 */
public final class RaisedFrameRenderer {
    private static final Identifier PAPER = PhotoMode.id("textures/entity/print_paper.png");
    static final float PIXEL = 1.0F / 16.0F;
    static final float WALL = 0.03125F;
    static final float PHOTO = -0.015F;
    /** Only a little deeper than the flat frames of the camera mod, which are one pixel. */
    static final float FRONT = -0.04375F;
    /** The planks repeat after this many pixels. Their seams run along row 3, so a rail starts below the first row. */
    private static final int TILE = 16;
    private static final float FIRST_ROW = 4.0F;

    private RaisedFrameRenderer() {
    }

    /** @return false if the print has none of our frames */
    public static boolean draw(PrintRenderStateAccessor state, PoseStack pose, SubmitNodeCollector out) {
        Print print = state.realcamera_album$print();
        String material = print == null ? null : PhotoFrames.materialOf(print.frame());
        if (material == null) {
            return false;
        }
        boolean ghost = state.realcamera_album$tint() != -1;
        if (state.realcamera_album$stand() != null) {
            // The camera mod draws its own standing prints with a flat border. Prints in our frames are stood up
            // smaller by StandingEntity, so its see-through preview would show them in the wrong size.
            return ghost;
        }
        float x = print.paperWidth() / 2.0F;
        float y = print.paperHeight() / 2.0F;
        // One pixel of frame on up to a single block, two on anything larger.
        float edge = print.size() <= 1 ? PIXEL : 2.0F * PIXEL;
        Identifier photo = state.realcamera_album$photo();
        pose.pushPose();
        pose.rotate(Axis.YP.rotationDegrees(180 - state.realcamera_album$direction().get2DDataValue() * 90));
        out.submitCustomGeometry(pose, type(PhotoFrames.texture(material), ghost), (p, b) -> {
            new Painter(p, b, state.realcamera_album$tint(), (px, py) -> light(state, print, px, py)).frame(x, y, edge);
        });
        boolean glows = ((GlowingPrint) state).realcamera_album$glows();
        out.submitCustomGeometry(pose, type(photo == null ? PAPER : photo, ghost), (p, b) ->
                new Painter(p, b, state.realcamera_album$tint(), (px, py) -> glows ? LightCoordsUtil.FULL_BRIGHT : light(state, print, px, py)).photo(print, x - edge, y - edge));
        pose.popPose();
        return true;
    }

    private static int light(PrintRenderStateAccessor state, Print print, float x, float y) {
        int[] light = state.realcamera_album$light();
        int i = Mth.clamp(Mth.floor(x + print.blocksWide() / 2.0F), 0, print.blocksWide() - 1);
        int j = Mth.clamp(Mth.floor(y + print.blocksHigh() / 2.0F), 0, print.blocksHigh() - 1);
        return light[Math.min(i + j * print.blocksWide(), light.length - 1)];
    }

    private static RenderType type(Identifier texture, boolean ghost) {
        return ghost ? RenderTypes.entityTranslucent(texture) : RenderTypes.entitySolid(texture);
    }

    interface LightAt {
        int light(float x, float y);
    }

    record Painter(PoseStack.Pose pose, VertexConsumer out, int tint, LightAt lights) {
        /** The outer edges are x and y away from the middle. */
        void frame(float x, float y, float edge) {
            rail(false, y - edge, y, -x, x);
            rail(false, -y, -y + edge, -x, x);
            rail(true, x - edge, x, -y + edge, y - edge);
            rail(true, -x, -x + edge, -y + edge, y - edge);
        }

        /** The wooden back of a frame that can be seen from behind. */
        void back(float x, float y) {
            for (float lo = -y; lo < y - 1.0E-4F; lo += 1.0F) {
                for (float r = -x; r < x - 1.0E-4F; r += 1.0F) {
                    float hi = Math.min(y, lo + 1.0F);
                    float l = Math.min(x, r + 1.0F);
                    int light = light((l + r) / 2.0F, (lo + hi) / 2.0F);
                    put(r, lo, WALL, 0.0F, hi - lo, 0.0F, 0.0F, 1.0F, light);
                    put(l, lo, WALL, l - r, hi - lo, 0.0F, 0.0F, 1.0F, light);
                    put(l, hi, WALL, l - r, 0.0F, 0.0F, 0.0F, 1.0F, light);
                    put(r, hi, WALL, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F, light);
                }
            }
        }

        /** An upright bar around the y axis. */
        void bar(float x, float z, float from, float to) {
            float[][] corners = {{x, -z}, {-x, -z}, {-x, z}, {x, z}};
            int light = light(0.0F, 0.0F);
            for (int side = 0; side < 4; side++) {
                float[] a = corners[side];
                float[] b = corners[(side + 1) % 4];
                float width = (Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1])) * 16.0F;
                float length = Math.min(TILE, (to - from) * 16.0F);
                float nx = side == 1 ? -1.0F : side == 3 ? 1.0F : 0.0F;
                float nz = side == 0 ? -1.0F : side == 2 ? 1.0F : 0.0F;
                vertex(a[0], from, a[1], 0.0F, 0.0F, nx, 0.0F, nz, light);
                vertex(b[0], from, b[1], 0.0F, width, nx, 0.0F, nz, light);
                vertex(b[0], to, b[1], length, width, nx, 0.0F, nz, light);
                vertex(a[0], to, a[1], length, 0.0F, nx, 0.0F, nz, light);
            }
            float across = 2.0F * x * 16.0F;
            float deep = 2.0F * z * 16.0F;
            vertex(x, to, -z, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, light);
            vertex(-x, to, -z, across, 0.0F, 0.0F, 1.0F, 0.0F, light);
            vertex(-x, to, z, across, deep, 0.0F, 1.0F, 0.0F, light);
            vertex(x, to, z, 0.0F, deep, 0.0F, 1.0F, 0.0F, light);
            vertex(x, from, z, 0.0F, 0.0F, 0.0F, -1.0F, 0.0F, light);
            vertex(-x, from, z, across, 0.0F, 0.0F, -1.0F, 0.0F, light);
            vertex(-x, from, -z, across, deep, 0.0F, -1.0F, 0.0F, light);
            vertex(x, from, -z, 0.0F, deep, 0.0F, -1.0F, 0.0F, light);
        }

        private int light(float x, float y) {
            return lights.light(x, y);
        }

        /** A bar from {@code from} to {@code to} along its length, {@code lo} to {@code hi} across. */
        void rail(boolean upright, float lo, float hi, float from, float to) {
            float width = (hi - lo) * 16.0F;
            float depth = (WALL - FRONT) * 16.0F;
            for (float a = from; a < to - 1.0E-4F; ) {
                float b = Math.min(to, (Mth.floor(a * 2.0F + 1.0E-3F) + 1) / 2.0F);
                float u0 = Mth.positiveModulo(a * 16.0F, TILE);
                float u1 = u0 + (b - a) * 16.0F;
                int light = upright ? light((lo + hi) / 2.0F, (a + b) / 2.0F) : light((a + b) / 2.0F, (lo + hi) / 2.0F);
                strip(upright, a, b, lo, FRONT, hi, FRONT, u0, u1, 0.0F, width, light);
                strip(upright, a, b, hi, FRONT, hi, WALL, u0, u1, width, width + depth, light);
                strip(upright, a, b, lo, WALL, lo, FRONT, u0, u1, width, width + depth, light);
                a = b;
            }
            if (!upright) {
                cap(from, lo, hi, -1, width, depth);
                cap(to, lo, hi, 1, width, depth);
            }
        }

        /** One long face of a rail, spanning from (c0, z0) to (c1, z1) in the plane across the rail. */
        private void strip(boolean upright, float a, float b, float c0, float z0, float c1, float z1,
                float u0, float u1, float v0, float v1, int light) {
            float across = z0 == z1 ? 0.0F : z0 < z1 ? 1.0F : -1.0F;
            float nz = z0 == z1 ? -1.0F : 0.0F;
            if (upright) {
                vertex(c0, a, z0, u0, v0, across, 0.0F, nz, light);
                vertex(c0, b, z0, u1, v0, across, 0.0F, nz, light);
                vertex(c1, b, z1, u1, v1, across, 0.0F, nz, light);
                vertex(c1, a, z1, u0, v1, across, 0.0F, nz, light);
            } else {
                vertex(b, c0, z0, u1, v0, 0.0F, across, nz, light);
                vertex(a, c0, z0, u0, v0, 0.0F, across, nz, light);
                vertex(a, c1, z1, u0, v1, 0.0F, across, nz, light);
                vertex(b, c1, z1, u1, v1, 0.0F, across, nz, light);
            }
        }

        /** The end of a horizontal rail, which is the outer side of the frame there. */
        private void cap(float x, float lo, float hi, int side, float width, float depth) {
            int light = light(x - side * 0.01F, (lo + hi) / 2.0F);
            float near = side > 0 ? WALL : FRONT;
            float far = side > 0 ? FRONT : WALL;
            float uNear = side > 0 ? depth : 0.0F;
            float uFar = side > 0 ? 0.0F : depth;
            vertex(x, lo, near, uNear, width, side, 0.0F, 0.0F, light);
            vertex(x, lo, far, uFar, width, side, 0.0F, 0.0F, light);
            vertex(x, hi, far, uFar, 0.0F, side, 0.0F, 0.0F, light);
            vertex(x, hi, near, uNear, 0.0F, side, 0.0F, 0.0F, light);
        }

        /** The picture, split at block borders so each part gets the light of its block. */
        void photo(Print print, float x, float y) {
            float left = print.blocksWide() / 2.0F;
            float bottom = print.blocksHigh() / 2.0F;
            for (int j = 0; j < print.blocksHigh(); j++) {
                float lo = Math.max(-y, j - bottom);
                float hi = Math.min(y, j + 1 - bottom);
                for (int i = 0; i < print.blocksWide(); i++) {
                    float r = Math.max(-x, i - left);
                    float l = Math.min(x, i + 1 - left);
                    if (l <= r || hi <= lo) {
                        continue;
                    }
                    int light = light((l + r) / 2.0F, (lo + hi) / 2.0F);
                    photoVertex(l, lo, x, y, light);
                    photoVertex(r, lo, x, y, light);
                    photoVertex(r, hi, x, y, light);
                    photoVertex(l, hi, x, y, light);
                }
            }
        }

        private void photoVertex(float px, float py, float x, float y, int light) {
            put(px, py, PHOTO, (x - px) / (2.0F * x), (y - py) / (2.0F * y), 0.0F, 0.0F, -1.0F, light);
        }

        private void vertex(float x, float y, float z, float u, float v, float nx, float ny, float nz, int light) {
            put(x, y, z, u / 16.0F, (FIRST_ROW + v) / 16.0F, nx, ny, nz, light);
        }

        void put(float x, float y, float z, float u, float v, float nx, float ny, float nz, int light) {
            out.addVertex(pose, x, y, z).setColor(tint).setUv(u, v)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        }
    }
}
