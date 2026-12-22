package de.rehleiin.realcameraalbum.client;

import de.rehleiin.realcameraalbum.RealCameraAlbum;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.gui.screens.MenuScreens;

public class RealCameraAlbumClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MenuScreens.register(RealCameraAlbum.ALBUM_MENU, AlbumScreen::new);
        EntityRendererRegistry.register(RealCameraAlbum.STANDING, StandingRenderer::new);
    }
}
