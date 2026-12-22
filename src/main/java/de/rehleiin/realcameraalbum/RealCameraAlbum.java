package de.rehleiin.realcameraalbum;

import java.util.List;
import java.util.function.Function;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;

public class RealCameraAlbum implements ModInitializer {
    public static final String MOD_ID = "realcamera_album";

    public static final DataComponentType<List<AlbumPage>> PAGES = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE, id("pages"),
            DataComponentType.<List<AlbumPage>>builder().persistent(AlbumPage.LIST_CODEC)
                    .networkSynchronized(AlbumPage.LIST_STREAM_CODEC).build());
    public static final Item PHOTO_ALBUM = item("photo_album", new Item.Properties().stacksTo(1), AlbumItem::new);
    public static final ExtendedMenuType<AlbumMenu, Integer> ALBUM_MENU = Registry.register(
            BuiltInRegistries.MENU, id("photo_album"), new ExtendedMenuType<>(AlbumMenu::new, ByteBufCodecs.VAR_INT));

    public static final EntityType<StandingEntity> STANDING = standing();

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    static Item item(String path, Item.Properties properties, Function<Item.Properties, Item> factory) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(path));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
    }

    private static EntityType<StandingEntity> standing() {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id("standing"));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
                EntityType.Builder.<StandingEntity>of(StandingEntity::new, MobCategory.MISC).noLootTable().sized(0.5F, 0.5F)
                        .clientTrackingRange(10).updateInterval(Integer.MAX_VALUE).build(key));
    }

    @Override
    public void onInitialize() {
        PhotoFrames.register();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("main"), FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.realcamera_album"))
                .icon(PHOTO_ALBUM::getDefaultInstance)
                .displayItems((parameters, output) -> {
                    output.accept(PHOTO_ALBUM);
                    PhotoFrames.ITEMS.values().forEach(output::accept);
                }).build());
        PayloadTypeRegistry.serverboundPlay().register(WritePagePayload.TYPE, WritePagePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(WritePagePayload.TYPE, (payload, context) -> {
            if (context.player().containerMenu instanceof AlbumMenu menu && menu.containerId == payload.containerId()) {
                menu.write(payload.page(), payload.caption(), payload.text());
            }
        });
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                PhotoFrames.useOnPrint(player, level, hand, entity));
    }
}
