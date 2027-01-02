package io.github.mchdf.mcutil.client.weapon;

import java.util.Locale;
import org.jspecify.annotations.Nullable;

/** The five kinds of dungeon weapon: 검, 도끼, 삼지창, 비도 and 공명포. */
enum Family {
	SWORD, AXE, TRIDENT, DAGGER, RESONANCE;

	/** The one the plugin calls this, or null for one the mod does not know. */
	static @Nullable Family of(String id) {
		for (Family family : values()) {
			if (family.name().toLowerCase(Locale.ROOT).equals(id)) {
				return family;
			}
		}
		return null;
	}
}
