package de.rehleiin.realcameraalbum.mixin;

import com.itsthejimjam.realcamera.client.print.PrintRenderState;
import com.itsthejimjam.realcamera.print.Print;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PrintRenderState.class)
public interface PrintRenderStateAccessor {
    @Accessor("direction")
    Direction realcamera_album$direction();

    @Accessor("print")
    Print realcamera_album$print();

    @Accessor("photo")
    Identifier realcamera_album$photo();

    @Accessor("tint")
    int realcamera_album$tint();

    @Accessor("light")
    int[] realcamera_album$light();
}
