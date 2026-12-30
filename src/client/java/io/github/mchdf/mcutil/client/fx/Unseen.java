package io.github.mchdf.mcutil.client.fx;

import java.util.HashSet;
import java.util.Set;

/** Mobs that are there but not drawn, because the player looks out of their eyes, and players on their way through a rift. */
public final class Unseen {
	private static final Set<Integer> HIDDEN = new HashSet<>();

	private Unseen() {
	}

	/** Forgets all of them, before the effects ask again. */
	static void begin() {
		HIDDEN.clear();
	}

	static void hide(int entity) {
		HIDDEN.add(entity);
	}

	public static boolean hides(int entity) {
		return HIDDEN.contains(entity);
	}
}
