package io.github.mchdf.mcutil.client.relic;

import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Scene;

/** A relic's effect that fades out where it is when it is cut short: by the server, or because its player is gone. */
abstract class Fading implements Effect {
	private static final double SECONDS = .3;

	/** How much of it is there, for everything it draws: 1, and less and less once it has been cut short. */
	protected double there = 1;
	private boolean begun;
	private boolean cut;

	/** Cuts short the one of this kind that is playing for this player, if any. */
	static void cut(Class<? extends Fading> kind, int who) {
		Fading playing = Effects.find(kind, who);
		if (playing != null) {
			playing.cut();
		}
	}

	void cut() {
		cut = true;
	}

	/** Once, before the first {@link #go}. */
	abstract void begin(Scene scene);

	/** {@link Effect#step} for as long as nothing cuts it short. */
	abstract boolean go(Scene scene, double dt);

	@Override
	public final boolean step(Scene scene, double dt) {
		if (cut || scene.gone()) {
			scene.stopped = false;
			scene.mute();
			there -= dt / SECONDS;
			return there > 0;
		}
		if (!begun) {
			begun = true;
			begin(scene);
		}
		return go(scene, dt);
	}
}
