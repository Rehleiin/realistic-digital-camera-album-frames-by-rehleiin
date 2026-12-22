package de.rehleiin.realcameraalbum.mixin;

import com.itsthejimjam.realcamera.menu.EditingStationMenu;
import de.rehleiin.realcameraalbum.PhotoFrames;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(EditingStationMenu.class)
public abstract class EditingStationMenuMixin {
    @ModifyArg(method = "print", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/SimpleContainer;setItem(ILnet/minecraft/world/item/ItemStack;)V"))
    private ItemStack realcamera_album$protectPrint(ItemStack print) {
        return PhotoFrames.protect(print);
    }
}
