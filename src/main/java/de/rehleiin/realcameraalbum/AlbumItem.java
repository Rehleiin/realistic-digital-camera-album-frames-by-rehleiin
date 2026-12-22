package de.rehleiin.realcameraalbum;

import java.util.function.Consumer;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public class AlbumItem extends Item {
    public AlbumItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server) {
            int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND;
            open(server, slot, player.getItemInHand(hand).getHoverName());
        }
        return InteractionResult.SUCCESS;
    }

    /** Sneaking lays the album down on a block, otherwise it opens as usual. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!context.isSecondaryUseActive() || context.getClickedFace() != Direction.UP) {
            return InteractionResult.PASS;
        }
        return StandingEntity.place(context);
    }

    /** @param place a slot of the inventory or {@link AlbumMenu#standing} */
    static void open(ServerPlayer player, int place, Component title) {
        player.openMenu(new Provider(place, title));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> builder, TooltipFlag flag) {
        int photos = AlbumPage.photoCount(stack);
        builder.accept(Component.translatable(photos == 1 ? "item.realcamera_album.photo_album.photo"
                : "item.realcamera_album.photo_album.photos", photos).withStyle(ChatFormatting.GRAY));
    }

    private record Provider(int place, Component title) implements ExtendedMenuProvider<Integer> {
        @Override
        public Integer getScreenOpeningData(ServerPlayer player) {
            return place;
        }

        @Override
        public Component getDisplayName() {
            return title;
        }

        @Override
        public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
            return new AlbumMenu(id, inventory, place);
        }
    }
}
