package de.rehleiin.realcameraalbum.mixin;

import com.itsthejimjam.realcamera.client.print.PrintRenderState;
import de.rehleiin.realcameraalbum.client.GlowingPrint;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(PrintRenderState.class)
public abstract class PrintRenderStateMixin implements GlowingPrint {
    @Unique
    private boolean realcamera_album$glows;

    @Override
    public boolean realcamera_album$glows() {
        return realcamera_album$glows;
    }

    @Override
    public void realcamera_album$setGlows(boolean glows) {
        realcamera_album$glows = glows;
    }
}
