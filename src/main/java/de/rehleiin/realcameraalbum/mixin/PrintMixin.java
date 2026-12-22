package de.rehleiin.realcameraalbum.mixin;

import com.itsthejimjam.realcamera.print.Print;
import de.rehleiin.realcameraalbum.PhotoFrames;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Print.class)
public abstract class PrintMixin {
    /** Lets our frames into the frame slot of the Editing Station. */
    @Inject(method = "isFrame", at = @At("HEAD"), cancellable = true)
    private static void realcamera_album$ourFrames(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (PhotoFrames.is(stack)) {
            cir.setReturnValue(true);
        }
    }
}
