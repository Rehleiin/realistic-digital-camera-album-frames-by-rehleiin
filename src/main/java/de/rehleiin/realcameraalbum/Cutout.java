package de.rehleiin.realcameraalbum;

import com.itsthejimjam.realcamera.print.Print;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/**
 * The part of a photo that a standing frame shows. The photo itself is never changed.
 *
 * @param shape width divided by height, or 0 for the shape of the photo
 * @param x     middle of the part, 0 to 1 from the left
 * @param y     middle of the part, 0 to 1 from the top
 * @param zoom  1 for as much of the photo as the shape allows
 */
public record Cutout(float shape, float x, float y, float zoom) {
    public static final float MAX_ZOOM = 4.0F;
    private static final float MAX_SHAPE = 3.0F;
    public static final Cutout WHOLE = new Cutout(0.0F, 0.5F, 0.5F, 1.0F);

    public static final Codec<Cutout> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.FLOAT.optionalFieldOf("shape", 0.0F).forGetter(Cutout::shape),
            Codec.FLOAT.optionalFieldOf("x", 0.5F).forGetter(Cutout::x),
            Codec.FLOAT.optionalFieldOf("y", 0.5F).forGetter(Cutout::y),
            Codec.FLOAT.optionalFieldOf("zoom", 1.0F).forGetter(Cutout::zoom)
    ).apply(i, Cutout::new));
    public static final StreamCodec<ByteBuf, Cutout> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, Cutout::shape,
            ByteBufCodecs.FLOAT, Cutout::x,
            ByteBufCodecs.FLOAT, Cutout::y,
            ByteBufCodecs.FLOAT, Cutout::zoom,
            Cutout::new);

    public Cutout {
        shape = shape > 0.0F ? Mth.clamp(shape, 1.0F / MAX_SHAPE, MAX_SHAPE) : 0.0F;
        x = Float.isFinite(x) ? Mth.clamp(x, 0.0F, 1.0F) : 0.5F;
        y = Float.isFinite(y) ? Mth.clamp(y, 0.0F, 1.0F) : 0.5F;
        zoom = Float.isFinite(zoom) ? Mth.clamp(zoom, 1.0F, MAX_ZOOM) : 1.0F;
    }

    /** The part itself, 0 to 1 from the upper left corner of the photo. */
    public record Area(float left, float top, float width, float height) {
        public float right() {
            return left + width;
        }

        public float bottom() {
            return top + height;
        }
    }

    public Area area(Print print) {
        float photo = (float) print.pixelW() / print.pixelH();
        float wanted = shape == 0.0F ? photo : shape;
        float width = Math.min(1.0F, wanted / photo) / zoom;
        float height = Math.min(1.0F, photo / wanted) / zoom;
        return new Area(Mth.clamp(x - width / 2.0F, 0.0F, 1.0F - width), Mth.clamp(y - height / 2.0F, 0.0F, 1.0F - height),
                width, height);
    }

    /** Width in blocks before it is scaled. The longer side stays as long as that of the whole print. */
    public float width(Print print) {
        return shape == 0.0F ? print.paperWidth() : longSide(print) * Math.min(1.0F, shape);
    }

    public float height(Print print) {
        return shape == 0.0F ? print.paperHeight() : longSide(print) * Math.min(1.0F, 1.0F / shape);
    }

    private static float longSide(Print print) {
        return Math.max(print.paperWidth(), print.paperHeight());
    }

    /** The same part moved by a share of the photo, without getting stuck behind its edge. */
    public Cutout moved(Print print, float byX, float byY) {
        Area area = area(print);
        float halfWidth = area.width() / 2.0F;
        float halfHeight = area.height() / 2.0F;
        return new Cutout(shape, Mth.clamp(area.left() + halfWidth + byX, halfWidth, 1.0F - halfWidth),
                Mth.clamp(area.top() + halfHeight + byY, halfHeight, 1.0F - halfHeight), zoom);
    }

    public Cutout withShape(float shape) {
        return new Cutout(shape, x, y, zoom);
    }

    public Cutout withZoom(float zoom) {
        return new Cutout(shape, x, y, zoom);
    }
}
