package io.github.mchdf.mcutil.client.pixel;

/** The mod's own pictures of what a player carries, by the plugin's ids. */
public final class Icons {
	private Icons() {
	}

	/** A vanilla item by its name, or with {@code "mcutil:"} before it a picture of the mod's own by its place under textures/. */
	public static Image item(String name) {
		return Images.get(name.startsWith("mcutil:") ? "mcutil:textures/" + name.substring("mcutil:".length()) + ".png"
				: "minecraft:textures/item/" + name + ".png");
	}

	/** A consumable, 16 by 16: one of its pixels on one GUI pixel. */
	public static Image consumable(String id) {
		return Images.get("mcutil:textures/icon/consumable/" + id + ".png");
	}

	/** A relic, 24 by 24 and so finer than a GUI pixel; on the HUD it takes up 16 by 16 of them. */
	public static Image relic(String id) {
		return Images.get("mcutil:textures/icon/relic/" + id + ".png");
	}
}
