package io.github.mchdf.mcutil.client.relic;

/**
 * What a relic makes of its key and tells the plugin, as docs/relics.md lists it. Everything happens in a client tick,
 * and {@code seconds} is how long the key has been down. The plugin checks all of it and answers with what there is to
 * see, or with {@code no}.
 */
interface Handling {
	void press();

	/** The key is still down, in every tick after the press. */
	default void hold(double seconds) {
	}

	default void release(double seconds) {
	}

	/** The key is down but no longer counts: a window opened, the player went down or wears another relic. */
	default void cancel() {
	}

	/** Every tick while the relic is worn, before anything else. */
	default void tick() {
	}

	/** Used at once, when the key goes down. */
	static Handling once(String relic) {
		return () -> Say.what(relic, "use");
	}

	/** Held to aim at a place or a mob, used on letting go. */
	static Handling aimed(String relic) {
		return new Handling() {
			@Override
			public void press() {
				Say.what(relic, "aim");
			}

			@Override
			public void release(double seconds) {
				Say.where(relic, "release");
			}

			@Override
			public void cancel() {
				Say.what(relic, "cancel");
			}
		};
	}
}
