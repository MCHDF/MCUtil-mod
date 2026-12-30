package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.pixel.Icons;
import java.util.List;

/** Every consumable and relic icon next to each other. */
public final class IconScenes {
	private static final List<String> CONSUMABLES = List.of("heal", "bomb", "fire_bottle", "frost_orb", "milk", "gale", "big_heal",
			"stoneskin", "berserk", "smoke_orb", "secret_bell", "rusty_key", "thunder_scroll", "wolf_whistle", "revive_lantern");
	private static final List<String> RELICS = List.of("charge_horn", "gust_rod", "echo_shard", "thorn_shell", "blood_tear", "greed_idol",
			"stopped_clock", "lightning_rod", "chain_hook", "tumbling_weight", "blood_brush", "rewind_glass", "puppet_string", "beating_heart",
			"torn_map", "black_star");

	private IconScenes() {
	}

	public static void add(Preview preview) {
		preview.scene("icons-consumable", 5 * 20 + 4, 3 * 20 + 4, (on, t) -> {
			for (int i = 0; i < CONSUMABLES.size(); i++) {
				on.image(Icons.consumable(CONSUMABLES.get(i)), 4 + i % 5 * 20, 4 + i / 5 * 20);
			}
		});
		preview.scene("icons-relic", 8 * 28 + 4, 2 * 28 + 4, (on, t) -> {
			for (int i = 0; i < RELICS.size(); i++) {
				on.image(Icons.relic(RELICS.get(i)), 4 + i % 8 * 28, 4 + i / 8 * 28);
			}
		});
	}
}
