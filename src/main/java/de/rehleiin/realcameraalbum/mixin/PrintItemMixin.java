package de.rehleiin.realcameraalbum.mixin;

import com.itsthejimjam.realcamera.print.PrintItem;
import de.rehleiin.realcameraalbum.PhotoFrames;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PrintItem.class)
public abstract class PrintItemMixin {
    /** The camera mod only hangs prints on walls. On top of a block a framed print is stood up instead. */
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void realcamera_album$standUp(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        InteractionResult result = PhotoFrames.standUp(context);
        if (result != InteractionResult.PASS) {
            cir.setReturnValue(result);
        }
    }
}
