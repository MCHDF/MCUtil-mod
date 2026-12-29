package io.github.mchdf.mcutil.client.weapon;

import static io.github.mchdf.mcutil.client.fx.Maths.chance;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Ground;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.fx.Wave;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.Vec3;

/** A thrown trident: water trails behind it, splashes where it strikes, and leads it back to the hand. It belongs to the trident. */
final class TridentFlight implements Effect {
	private static final int LENGTH = 16;
	private static final double SPACING = .45;
	/** Points of its trail that catch up with it every second while it waits. */
	private static final double CATCH_UP = 60;
	/** After so many seconds in one place it has struck something. */
	private static final double REST = .06;
	/** How far below it the floor may be that it lies on. */
	private static final double LYING = .3;
	private final int thrower;
	private final Weapon weapon;
	private Trail trail;
	private Vec3 direction;
	private double resting;
	private boolean struck;
	private boolean returning;

	TridentFlight(int thrower, Weapon weapon) {
		this.thrower = thrower;
		this.weapon = weapon;
	}

	/** The server says that it has hit a mob and does not go on. */
	static void strike(int trident) {
		TridentFlight flight = Effects.find(TridentFlight.class, trident);
		if (flight != null) {
			flight.struck = true;
		}
	}

	@Override
	public boolean step(Scene scene, double dt) {
		if (scene.gone()) {
			if (returning) {
				Strike.play(thrower, Trident::caught);
			}
			return false;
		}
		Vec3 at = scene.me().feet();
		if (trail == null) {
			Body from = scene.body(thrower);
			trail = new Trail(from == null ? at : Aim.muzzle(from), at, LENGTH, SPACING);
			direction = from == null ? scene.me().look() : from.look();
		}
		if (!returning && returns(scene.me().id())) {
			returning = true;
			struck = true;
		}
		Vec3 before = trail.points().getLast();
		boolean moved = trail.to(at) > 1e-3;
		resting = moved ? 0 : resting + dt;
		if (moved && !struck) {
			direction = at.subtract(before).normalize();
		}
		if (!struck && resting > REST) {
			struck = true;
			splash(scene, at);
		}
		if (struck && !returning) {
			trail.shorten(dt * CATCH_UP);
		}
		double k = weapon.force();
		if (chance(30 * k, dt)) {
			scene.burst(at, 1, Pieces.drops(Hues.SEA).speed(.8).life(.5).size(.04).gravity(5));
		}
		return true;
	}

	private static boolean returns(int id) {
		return Minecraft.getInstance().level.getEntity(id) instanceof AbstractArrow arrow && arrow.isNoPhysics();
	}

	private void splash(Scene scene, Vec3 at) {
		double k = weapon.force();
		double floor = Ground.below(at);
		boolean lying = at.y - floor < LYING;
		Wave wave = scene.wave(lying ? new Vec3(at.x, floor + .05, at.z) : at, .8 + .5 * k, Hues.SEA).life(.5);
		if (!lying) {
			wave.facing(direction);
		}
		scene.burst(at, (int) Math.round(8 + 9 * k), Pieces.drops(Hues.SEA).speed(3.4).up(1.4).life(.7).gravity(11));
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		if (trail == null) {
			return;
		}
		if (trail.points().size() > 2) {
			double wide = .04 + .085 * weapon.force();
			double there = returning ? .95 * .5 : .95;
			Light c = Trident.water(weapon);
			d.ribbon(trail.points(), v -> wide * v, v -> c.fade(v * there), Style.ENERGY, 4, 8, 5);
			d.ribbon(trail.points(), v -> .018 * v, v -> Hues.WHITE.fade(v * .8), Style.STREAK, 0, 0, 0);
		}
		d.lamp(scene.me().feet(), 3.5, Hues.SEA.times(.35));
	}
}
