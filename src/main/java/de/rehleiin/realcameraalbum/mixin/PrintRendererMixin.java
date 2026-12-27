package de.rehleiin.realcameraalbum.mixin;

import com.itsthejimjam.realcamera.client.print.PrintRenderState;
import com.itsthejimjam.realcamera.client.print.PrintRenderer;
import com.itsthejimjam.realcamera.print.PrintEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import de.rehleiin.realcameraalbum.PhotoFrames;
import de.rehleiin.realcameraalbum.client.GlowingPrint;
import de.rehleiin.realcameraalbum.client.RaisedFrameRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PrintRenderer.class)
public abstract class PrintRendererMixin {
    @Inject(method = "extract", at = @At("TAIL"))
    private static void realcamera_album$glow(PrintEntity entity, PrintRenderState state, CallbackInfo ci) {
        ((GlowingPrint) state).realcamera_album$setGlows(PhotoFrames.glows(entity.getItem()));
    }

    @Inject(method = "draw", at = @At("HEAD"), cancellable = true)
    private static void realcamera_album$raisedFrame(PrintRenderState state, PoseStack pose, SubmitNodeCollector out, CallbackInfo ci) {
        if (RaisedFrameRenderer.draw((PrintRenderStateAccessor) state, pose, out)) {
            ci.cancel();
        }
    }
}
