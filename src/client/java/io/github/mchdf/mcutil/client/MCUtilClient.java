package io.github.mchdf.mcutil.client;

import io.github.mchdf.mcutil.client.boss.BossHud;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.hud.DungeonHud;
import io.github.mchdf.mcutil.client.info.InfoHud;
import net.fabricmc.api.ClientModInitializer;

public class MCUtilClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		Settings.load();
		GameImages.init();
		Link.init();
		Hud.init();
		// One line per part of the dungeon; each registers its own layers, keys and message listeners.
		DungeonHud.init();
		BossHud.init();
		InfoHud.init();
	}
}
