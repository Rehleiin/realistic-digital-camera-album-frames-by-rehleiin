package de.rehleiin.realcameraalbum.mixin;

import com.itsthejimjam.realcamera.print.PrintEntity;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PrintEntity.class)
public interface PrintEntityAccessor {
    @Accessor("DATA_ITEM")
    static EntityDataAccessor<ItemStack> realcamera_album$item() {
        throw new AssertionError();
    }
}
