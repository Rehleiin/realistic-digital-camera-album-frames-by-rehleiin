package de.rehleiin.realcameraalbum.mixin;

import com.itsthejimjam.realcamera.client.print.PrintFrame;
import de.rehleiin.realcameraalbum.PhotoFrames;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(PrintFrame.class)
public abstract class PrintFrameMixin {
    /** Prints held as an item keep the camera mod's flat border, in the material of the frame. */
    @ModifyVariable(method = "of", at = @At("HEAD"), argsOnly = true)
    private static String realcamera_album$border(String frame) {
        return PhotoFrames.plainLook(frame);
    }
}
