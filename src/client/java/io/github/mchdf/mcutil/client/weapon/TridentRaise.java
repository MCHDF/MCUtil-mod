package io.github.mchdf.mcutil.client.weapon;

import static io.github.mchdf.mcutil.client.fx.Maths.clamp;

import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;

/** A trident held ready: a ring of water closes before it as soon as it can be thrown. */
final class TridentRaise implements Effect {
	/** The game lets go of one held for less than half a second without throwing it. */
	private static final double READY = .5;
	private static final double CLOSING = .25;
	private final Weapon weapon;
	private double held;

	TridentRaise(Weapon weapon) {
		this.weapon = weapon;
	}

	@Override
	public boolean step(Scene scene, double dt) {
		held = Using.seconds(scene.me().id(), weapon);
		return held >= 0;
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		if (held > READY) {
			double u = clamp((held - READY) / CLOSING);
			d.over().flat(d.view(.16, .10, -1.5), .20 + .16 * (1 - u), Hues.SEA.fade(u * .7), Style.WAVE, .78, .10, 1, d.right(), d.up());
		}
	}
}
