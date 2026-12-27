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
    /** On top of a block, prints in our frames stand in their raised frame. The camera mod stands up all others. */
    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void realcamera_album$standUp(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        InteractionResult result = PhotoFrames.standUp(context);
        if (result != InteractionResult.PASS) {
            cir.setReturnValue(result);
        }
    }
}
