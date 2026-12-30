package io.github.mchdf.mcutil.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.mchdf.mcutil.client.pixel.Image;
import io.github.mchdf.mcutil.client.pixel.Images;
import java.io.IOException;
import java.io.InputStream;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.server.packs.resources.ReloadableResourceManager;

/** Lets {@link Images} read from the game's resources, so resource packs count too. */
final class GameImages {
	private GameImages() {
	}

	static void init() {
		Images.open(path -> Minecraft.getInstance().getResourceManager().open(Identifier.parse(path)), GameImages::decode);
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
			if (client.getResourceManager() instanceof ReloadableResourceManager resources) {
				resources.registerReloadListener((ResourceManagerReloadListener) manager -> Images.forget());
			}
		});
	}

	private static Image decode(InputStream in) throws IOException {
		try (NativeImage image = NativeImage.read(in)) {
			return new Image(image.getWidth(), image.getHeight(), image.getPixels());
		}
	}
}
