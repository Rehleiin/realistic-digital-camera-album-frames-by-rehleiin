package de.rehleiin.realcameraalbum;

import com.itsthejimjam.realcamera.PhotoMode;
import com.itsthejimjam.realcamera.print.Print;
import com.itsthejimjam.realcamera.print.PrintEntity;
import de.rehleiin.realcameraalbum.mixin.PrintEntityAccessor;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** The raised frames, and which frame of a print is made of which material. */
public final class PhotoFrames {
    private static final String DIAMOND = "diamond";
    private static final String NETHERITE = "netherite";
    public static final List<String> MATERIALS = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak",
            "mangrove", "cherry", "pale_oak", "poplar", "bamboo", "crimson", "warped", "quartz", DIAMOND, NETHERITE);
    public static final Map<String, Item> ITEMS = new LinkedHashMap<>();

    private static final String BEAUTIFY = "beautify";
    private static final String OURS_SUFFIX = "_photo_frame";
    private static final String BEAUTIFY_SUFFIX = "_picture_frame";

    private PhotoFrames() {
    }

    static void register() {
        for (String material : MATERIALS) {
            Item.Properties properties = new Item.Properties();
            if (material.equals(NETHERITE)) {
                properties.fireResistant();
            }
            ITEMS.put(material, RealCameraAlbum.item(material + OURS_SUFFIX, properties, Item::new));
        }
    }

    public static boolean is(ItemStack stack) {
        return ITEMS.containsValue(stack.getItem());
    }

    /** The material of a frame of ours or of Beautify, or null for any other block or dye. */
    public static String materialOf(String frame) {
        Identifier id = frame.isEmpty() ? null : Identifier.tryParse(frame);
        if (id == null) {
            return null;
        }
        String suffix = id.getNamespace().equals(RealCameraAlbum.MOD_ID) ? OURS_SUFFIX
                : id.getNamespace().equals(BEAUTIFY) ? BEAUTIFY_SUFFIX : null;
        if (suffix == null || !id.getPath().endsWith(suffix)) {
            return null;
        }
        String material = id.getPath().substring(0, id.getPath().length() - suffix.length());
        return MATERIALS.contains(material) ? material : null;
    }

    /** The block Realistic Digital Camera should draw where it only knows flat borders. */
    public static String plainLook(String frame) {
        String material = materialOf(frame);
        if (material == null) {
            return frame;
        }
        return "minecraft:" + material + (isWood(material) ? "_planks" : "_block");
    }

    private static boolean isWood(String material) {
        return !material.equals("quartz") && !material.equals(DIAMOND) && !material.equals(NETHERITE);
    }

    /** The block texture a frame is made of, so it always looks like the active resource pack. */
    public static Identifier texture(String material) {
        String block = isWood(material) ? material + "_planks" : material.equals("quartz") ? "quartz_block_side" : material + "_block";
        return Identifier.withDefaultNamespace("textures/block/" + block + ".png");
    }

    /** A print in one of our frames. */
    static boolean isFramed(ItemStack stack) {
        Print print = stack.get(PhotoMode.PRINT);
        return print != null && materialOf(print.frame()) != null;
    }

    /** Photos shine in the dark in a diamond frame, or in any other frame with glow ink on it. */
    public static boolean glows(ItemStack stack) {
        return isFramed(stack) && (GlowInk.glows(stack) || DIAMOND.equals(materialOf(stack.get(PhotoMode.PRINT).frame())));
    }

    /** Photos in a netherite frame survive fire, lava and explosions. */
    public static boolean isIndestructible(Print print) {
        return print != null && NETHERITE.equals(materialOf(print.frame()));
    }

    /** Lets a print in a netherite frame survive fire and lava as an item, too. */
    public static ItemStack protect(ItemStack stack) {
        if (isIndestructible(stack.get(PhotoMode.PRINT))) {
            stack.set(DataComponents.DAMAGE_RESISTANT,
                    ITEMS.get(NETHERITE).getDefaultInstance().get(DataComponents.DAMAGE_RESISTANT));
        }
        return stack;
    }

    /** @return PASS unless the top of a block was clicked with a print in one of our frames */
    public static InteractionResult standUp(UseOnContext context) {
        Print print = context.getItemInHand().get(PhotoMode.PRINT);
        if (!StandingEntity.canStand(print) || context.getClickedFace() != Direction.UP) {
            return InteractionResult.PASS;
        }
        return StandingEntity.place(context);
    }

    /** A print that already hangs on the wall gets its frame, or glow ink, by using that on it. */
    static InteractionResult useOnPrint(Player player, Level level, InteractionHand hand, Entity entity) {
        ItemStack held = player.getItemInHand(hand);
        if (!(entity instanceof PrintEntity hanging) || player.isSpectator() || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        ItemStack inked = GlowInk.apply(held, hanging.getItem());
        if (inked != null) {
            if (!level.isClientSide()) {
                hanging.getEntityData().set(PrintEntityAccessor.realcamera_album$item(), inked);
                GlowInk.use(player, held, hanging);
            }
            return InteractionResult.SUCCESS;
        }
        if (!is(held)) {
            return InteractionResult.PASS;
        }
        Print print = hanging.print();
        if (print == null || !print.frame().isEmpty()) {
            return InteractionResult.PASS;
        }
        int needed = Print.frameFor(print.pixelW(), print.pixelH(), print.size());
        if (!player.hasInfiniteMaterials() && held.getCount() < needed) {
            if (level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("item.realcamera_album.frame.too_few", needed));
            }
            return InteractionResult.CONSUME;
        }
        if (!level.isClientSide()) {
            ItemStack framed = hanging.getItem().copy();
            framed.set(PhotoMode.PRINT, new Print(print.photo(), print.pixelW(), print.pixelH(), print.size(),
                    print.by(), print.day(), BuiltInRegistries.ITEM.getKey(held.getItem()).toString()));
            hanging.getEntityData().set(PrintEntityAccessor.realcamera_album$item(), protect(framed));
            hanging.playSound(SoundEvents.ITEM_FRAME_PLACE, 1.0F, 1.0F);
            held.consume(needed, player);
        }
        return InteractionResult.SUCCESS;
    }
}
