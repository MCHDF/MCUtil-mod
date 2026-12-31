package io.github.mchdf.mcutil.client;

import io.github.mchdf.mcutil.client.boss.BossHud;
import io.github.mchdf.mcutil.client.entrance.Entrances;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.gear.GearScreen;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.hud.DungeonHud;
import io.github.mchdf.mcutil.client.info.InfoHud;
import io.github.mchdf.mcutil.client.relic.Relics;
import io.github.mchdf.mcutil.client.shop.ShopScreen;
import io.github.mchdf.mcutil.client.weapon.Weapons;
import net.fabricmc.api.ClientModInitializer;

public class MCUtilClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		Settings.load();
		GameImages.init();
		Link.init();
		Hud.init();
		Effects.init();
		Relics.init();
		Weapons.init();
		// One line per part of the dungeon; each registers its own layers, keys and message listeners.
		DungeonHud.init();
		Entrances.init();
		BossHud.init();
		InfoHud.init();
		GearScreen.listen();
		ShopScreen.register();
	}
}
