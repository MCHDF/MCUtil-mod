package io.github.mchdf.mcutil.client.weapon;

import static io.github.mchdf.mcutil.client.fx.Maths.clamp;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import net.minecraft.world.phys.Vec3;

/** An arrow in the air. One from a fully drawn bow leaves a trail in the tier's colour. It belongs to the arrow. */
final class ArrowFlight implements Effect {
	private static final int LENGTH = 48;
	private static final double SPACING = .9;
	private static final double FADE = .45;
	/** After so many seconds in one place it is stuck in a wall. */
	private static final double REST = .06;
	private final int shooter;
	private final Weapon weapon;
	private final boolean full;
	private Trail trail;
	private double resting;
	/** How long ago its flight ended, or less than 0. */
	private double over = -1;

	ArrowFlight(int shooter, Weapon weapon, boolean full) {
		this.shooter = shooter;
		this.weapon = weapon;
		this.full = full;
	}

	/** The server says that it has hit a mob here and does not go on. */
	static void strike(int arrow, Vec3 at) {
		ArrowFlight flight = Effects.find(ArrowFlight.class, arrow);
		if (flight != null && flight.trail != null && flight.over < 0) {
			flight.trail.to(at);
			flight.over = 0;
		}
	}

	@Override
	public boolean step(Scene scene, double dt) {
		if (over >= 0) {
			over += dt;
			return over < FADE;
		}
		Vec3 at = scene.me().feet();
		if (trail == null) {
			Body from = scene.body(shooter);
			trail = new Trail(from == null ? at : Aim.muzzle(from), at, LENGTH, SPACING);
		}
		if (scene.gone()) {
			over = 0;
			return true;
		}
		resting = trail.to(at) > 1e-3 ? 0 : resting + dt;
		if (resting > REST) {
			over = 0;
			scene.burst(at, 8, Pieces.drops(weapon.tone(1.4)).speed(2.4));
		}
		return true;
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		if (trail == null) {
			return;
		}
		double k = weapon.force();
		double on = over < 0 ? 1 : clamp(1 - over / FADE);
		if (full && trail.points().size() > 2) {
			Light c = weapon.tone(1.4);
			d.ribbon(trail.points(), v -> (.03 + .05 * k) * (.35 + .65 * v), v -> c.fade((.25 + .75 * v) * on * Math.min(1, v * 6)), Style.ENERGY, 3, 9, 3);
			if (weapon.rank() > 0) {
				d.ribbon(trail.points(), v -> .010 + .012 * v, v -> Hues.WHITE.fade((.2 + .8 * v) * on * Math.min(1, v * 6)), Style.ENERGY, 2, 4, 1);
			}
		}
		if (over < 0) {
			d.lamp(scene.me().feet(), 3, weapon.tone(.22 * k));
		}
	}
}
