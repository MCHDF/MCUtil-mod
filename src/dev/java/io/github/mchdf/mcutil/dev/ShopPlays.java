package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.net.Wire;

/** The merchant right-clicked in a world of one's own: {@code tools/play do 'call io.github.mchdf.mcutil.dev.ShopPlays#open'}. */
final class ShopPlays {
	private static int id;

	private ShopPlays() {
	}

	static String open() {
		Wire.Shop shop = ShopScenes.shop();
		// The plugin counts its windows too: one that was closed never opens again.
		Session.accept(new Wire.Shop(true, ++id, shop.rerolls(), shop.rerollPrice(), shop.rerollNext(), shop.silver(), shop.tokens(), shop.goods(), shop.worn(),
				shop.wornArmor()));
		return "open";
	}
}
