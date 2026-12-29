package io.github.mchdf.mcutil.client;

import io.github.mchdf.mcutil.client.gear.GearScreen;
import io.github.mchdf.mcutil.client.gui.Hud;
import net.fabricmc.api.ClientModInitializer;

public class MCUtilClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		Settings.load();
		GameImages.init();
		Link.init();
		Hud.init();
		// One line per part of the dungeon; each registers its own layers, keys and message listeners.
		GearScreen.listen();
	}
}
