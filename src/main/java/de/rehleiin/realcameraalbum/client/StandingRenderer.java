package de.rehleiin.realcameraalbum.client;

import com.itsthejimjam.realcamera.PhotoMode;
import com.itsthejimjam.realcamera.client.print.PrintPhotos;
import com.itsthejimjam.realcamera.print.Print;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import de.rehleiin.realcameraalbum.AlbumPage;
import de.rehleiin.realcameraalbum.Cutout;
import de.rehleiin.realcameraalbum.PhotoFrames;
import de.rehleiin.realcameraalbum.RealCameraAlbum;
import de.rehleiin.realcameraalbum.StandingEntity;
import de.rehleiin.realcameraalbum.client.RaisedFrameRenderer.Painter;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;

/** Framed photos that lean back a little on a leg, and albums. */
public class StandingRenderer extends EntityRenderer<StandingEntity, StandingRenderer.State> {
    private static final Identifier PAPER = PhotoMode.id("textures/entity/print_paper.png");
    private static final float LEAN = 12.0F;
    private static final float PIXEL = RaisedFrameRenderer.PIXEL;
    private static final float THICKNESS = RaisedFrameRenderer.WALL - RaisedFrameRenderer.FRONT;

    public StandingRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    public static class State extends EntityRenderState {
        /** null for a framed photo. */
        StandingEntity.Look album;
        float facing;
        /** The framed photo. */
        Print print;
        Cutout cutout = Cutout.WHOLE;
        /** Of the photo, or of the title of the album. */
        boolean glows;
        /** The photo on the cover, or the two on the open pages. Pages without one are null. */
        List<Print> prints = List.of();
        DyeColor cover;
        /** null for an album without a name. */
        Component title;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(StandingEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.facing = entity.facing();
        state.album = entity.isAlbum() ? entity.look() : null;
        state.glows = entity.glows();
        state.print = entity.print();
        state.cutout = entity.cutout();
        state.prints = entity.isAlbum() ? shownPhotos(entity) : List.of();
        state.cover = entity.getItem().get(RealCameraAlbum.COVER);
        state.title = entity.isAlbum() ? entity.getItem().get(DataComponents.CUSTOM_NAME) : null;
    }

    private static List<Print> shownPhotos(StandingEntity entity) {
        if (entity.look() == StandingEntity.Look.OPEN && entity.getItem().has(RealCameraAlbum.OPEN_AT)) {
            int left = AlbumPage.openAt(entity.getItem());
            return Arrays.asList(AlbumPage.at(entity.getItem(), left).print(), AlbumPage.at(entity.getItem(), left + 1).print());
        }
        return AlbumPage.pages(entity.getItem()).stream().map(AlbumPage::print).filter(Objects::nonNull).limit(2).toList();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        pose.pushPose();
        pose.rotate(Axis.YP.rotationDegrees(180.0F - state.facing));
        if (state.album != null) {
            AlbumPainter.draw(state, pose, out);
        } else if (state.print != null) {
            frame(state, state.print, pose, out);
        }
        pose.popPose();
        super.submit(state, pose, out, camera);
    }

    private static void frame(State state, Print print, PoseStack pose, SubmitNodeCollector out) {
        String material = PhotoFrames.materialOf(print.frame());
        if (material == null) {
            return;
        }
        float scale = StandingEntity.scale(print);
        float x = state.cutout.width(print) * scale / 2.0F;
        float y = state.cutout.height(print) * scale / 2.0F;
        float edge = print.size() <= 2 ? PIXEL : 2.0F * PIXEL;
        leg(state, material, 2.0F * y, pose, out);
        pose.pushPose();
        lean(2.0F * y, pose);
        pose.translate(0.0F, y, -RaisedFrameRenderer.WALL);
        out.submitCustomGeometry(pose, RenderTypes.entitySolid(PhotoFrames.texture(material)), (p, b) -> {
            Painter painter = painter(p, b, state.lightCoords);
            painter.frame(x, y, edge);
            painter.back(x, y);
        });
        float px = x - edge;
        float py = y - edge;
        int photoLight = state.glows ? LightCoordsUtil.FULL_BRIGHT : state.lightCoords;
        out.submitCustomGeometry(pose, photo(print), (p, b) ->
                picture(painter(p, b, photoLight), photoLight, -px, px, -py, py, RaisedFrameRenderer.PHOTO, state.cutout.area(print)));
        pose.popPose();
    }

    static RenderType photo(Print print) {
        Identifier photo = PrintPhotos.texture(print.photo());
        return RenderTypes.entitySolid(photo == null ? PAPER : photo);
    }

    static Painter painter(PoseStack.Pose pose, VertexConsumer out, int light) {
        return new Painter(pose, out, -1, (x, y) -> light);
    }

    /** Moves the origin to the lower back edge of something of that height that leans back. */
    private static void lean(float height, PoseStack pose) {
        pose.translate(0.0F, 0.0F, base(height));
        pose.rotate(Axis.XP.rotationDegrees(LEAN));
    }

    /** Keeps the whole thing, from the front to the end of the leg, around the middle. */
    private static float base(float height) {
        return THICKNESS / 2.0F - 0.2F * height;
    }

    /** A leg from two thirds up the back down to the table. */
    private static void leg(State state, String material, float height, PoseStack pose, SubmitNodeCollector out) {
        float lean = LEAN * Mth.DEG_TO_RAD;
        float up = height * 0.66F;
        float topY = up * Mth.cos(lean);
        float topZ = up * Mth.sin(lean);
        float reach = 0.4F * height - topZ;
        pose.pushPose();
        pose.translate(0.0F, topY, base(height) + topZ);
        pose.rotate(Axis.XP.rotation(-(float) Math.atan2(reach, topY)));
        float length = Mth.sqrt(reach * reach + topY * topY);
        out.submitCustomGeometry(pose, RenderTypes.entitySolid(PhotoFrames.texture(material)), (p, b) ->
                painter(p, b, state.lightCoords).bar(PIXEL, PIXEL / 4.0F, -length, 0.0F));
        pose.popPose();
    }

    /** An upright picture. */
    private static void picture(Painter painter, int light, float right, float left, float low, float high, float z,
            Cutout.Area area) {
        painter.put(left, low, z, area.left(), area.bottom(), 0.0F, 0.0F, -1.0F, light);
        painter.put(right, low, z, area.right(), area.bottom(), 0.0F, 0.0F, -1.0F, light);
        painter.put(right, high, z, area.right(), area.top(), 0.0F, 0.0F, -1.0F, light);
        painter.put(left, high, z, area.left(), area.top(), 0.0F, 0.0F, -1.0F, light);
    }
}
