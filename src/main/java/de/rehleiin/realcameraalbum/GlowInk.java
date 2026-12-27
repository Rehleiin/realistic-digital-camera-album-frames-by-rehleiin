package de.rehleiin.realcameraalbum;

import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Glow ink makes framed photos and album titles shine, an ink sac takes it away again, as on signs. */
final class GlowInk {
    private GlowInk() {
    }

    static boolean glows(ItemStack stack) {
        return stack.has(RealCameraAlbum.GLOWING);
    }

    private static boolean canGlow(ItemStack stack) {
        return stack.is(RealCameraAlbum.PHOTO_ALBUM) ? stack.has(DataComponents.CUSTOM_NAME) : PhotoFrames.isFramed(stack);
    }

    /** @return a changed copy of the item, or null if the held item is no ink or would change nothing */
    static ItemStack apply(ItemStack held, ItemStack stack) {
        boolean glow = held.is(Items.GLOW_INK_SAC);
        if (!glow && !held.is(Items.INK_SAC) || glow == glows(stack) || !canGlow(stack)) {
            return null;
        }
        ItemStack changed = stack.copy();
        if (glow) {
            changed.set(RealCameraAlbum.GLOWING, Unit.INSTANCE);
        } else {
            changed.remove(RealCameraAlbum.GLOWING);
        }
        return changed;
    }

    static void use(Player player, ItemStack held, Entity entity) {
        entity.playSound(held.is(Items.GLOW_INK_SAC) ? SoundEvents.GLOW_INK_SAC_USE : SoundEvents.INK_SAC_USE, 1.0F, 1.0F);
        held.consume(1, player);
    }
}
