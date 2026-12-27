package de.rehleiin.realcameraalbum;

import com.mojang.serialization.Codec;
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
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;

public class RealCameraAlbum implements ModInitializer {
    public static final String MOD_ID = "realcamera_album";

    public static final DataComponentType<List<AlbumPage>> PAGES = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE, id("pages"),
            DataComponentType.<List<AlbumPage>>builder().persistent(AlbumPage.LIST_CODEC)
                    .networkSynchronized(AlbumPage.LIST_STREAM_CODEC).build());
    /** Colour of the cover, brown leather without it. */
    public static final DataComponentType<DyeColor> COVER = component("cover", DyeColor.CODEC, DyeColor.STREAM_CODEC);
    /** Left one of the two pages an album was last opened at. */
    public static final DataComponentType<Integer> OPEN_AT = component("open_at",
            Codec.intRange(0, AlbumPage.MAX_PAGES - 1), ByteBufCodecs.VAR_INT);
    /** The part of its photo that a print shows in a standing frame. */
    public static final DataComponentType<Cutout> CUTOUT = component("cutout", Cutout.CODEC, Cutout.STREAM_CODEC);
    /** Has glow ink on it. */
    public static final DataComponentType<Unit> GLOWING = component("glowing", Unit.CODEC, Unit.STREAM_CODEC);
    public static final Item PHOTO_ALBUM = item("photo_album", new Item.Properties().stacksTo(1), AlbumItem::new);
    public static final ExtendedMenuType<AlbumMenu, Integer> ALBUM_MENU = Registry.register(
            BuiltInRegistries.MENU, id("photo_album"), new ExtendedMenuType<>(AlbumMenu::new, ByteBufCodecs.VAR_INT));

    public static final EntityType<StandingEntity> STANDING = standing();

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    private static <T> DataComponentType<T> component(String path, Codec<T> codec,
            StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec) {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id(path),
                DataComponentType.<T>builder().persistent(codec).networkSynchronized(streamCodec).build());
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
        PayloadTypeRegistry.serverboundPlay().register(AdjustFramePayload.TYPE, AdjustFramePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(AdjustFramePayload.TYPE, (payload, context) -> {
            if (context.player().level().getEntity(payload.entity()) instanceof StandingEntity frame) {
                frame.adjust(context.player(), payload.cutout(), payload.turn());
            }
        });
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                PhotoFrames.useOnPrint(player, level, hand, entity));
    }
}
