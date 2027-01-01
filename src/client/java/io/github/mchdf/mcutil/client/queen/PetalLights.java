package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.UP;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.net.QueenActs;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Petals of light in the white void: those she pours out, the great flower in the middle of the floor, and those that only drift by. */
final class PetalLights {
	/**
	 * One round of the great flower's petals.
	 *
	 * @param out how far from the middle they grow
	 * @param length half as long as they are, and {@code wide} half as wide
	 * @param steep how steeply they stand once the flower is open; before that all of them are nearly upright
	 * @param speed how fast the round turns
	 */
	private record Round(int petals, double out, double length, double wide, double steep, double speed) {
	}

	/** One petal of the great flower as it is now: its middle, and from there to its side and to its tip. */
	private record Grown(Vec3 p, Vec3 side, Vec3 tip, double seed, double hot) {
	}

	private static final List<Round> FLOWER = List.of(new Round(9, 1.05, 1.25, .475, .62, .10), new Round(9, .72, 1.175, .40, 1.00, -.13),
			new Round(6, .42, 1.0, .31, 1.32, .2));
	private static final double UPRIGHT = 1.52;
	/** So many drift by at the most, and fall for ever through a space so high that begins above everybody's head. */
	private static final int DRIFTING = 84;
	private static final double DRIFT_HIGH = 12;
	private static final double DRIFT_FROM = 2.7;

	private final Fight fight;
	private final Awake aw;
	private final double t;
	private final Pen pen;
	private final Vec3 eye;

	private PetalLights(Fight fight, Pen pen) {
		this.fight = fight;
		aw = fight.aw;
		t = fight.t;
		this.pen = pen;
		eye = pen.eyes().at();
	}

	static void draw(Fight fight, Pen pen) {
		PetalLights lights = new PetalLights(fight, pen);
		lights.poured();
		lights.flower();
		lights.drifting();
	}

	/** Petals hide what is behind them, so the far ones have to come first. */
	private <T> Comparator<T> farFirst(Function<T, Vec3> middle) {
		return Comparator.comparingDouble(petal -> -middle.apply(petal).distanceToSqr(eye));
	}

	private void poured() {
		List<Awake.Petal> all = new ArrayList<>(aw.petals);
		all.sort(farFirst(petal -> petal.p));
		Vec3 her = fight.head().p();
		for (Awake.Petal petal : all) {
			boolean back = petal.back >= 0;
			double seed = petal.is.seed();
			boolean calm = petal.is.calm();
			Vec3 way = back ? unit(her.subtract(petal.p)) : petal.d;
			double roll = back ? 0 : .5 * Math.sin(t * 4 + seed * 30);
			double hot = back ? 1 : petal.age < QueenActs.PETAL_FLIES ? .6 : .15;
			petal(petal.p, way, roll, calm ? .575 : .46, petal.fade * ramp(petal.p.distanceTo(eye), .25, 1.1), seed, hot, calm);
		}
	}

	/** As long as petals pour out of her a flower stands open in the middle of the floor, and is lit up when she strikes. */
	private void flower() {
		double open = aw.flower;
		if (open <= .01) {
			return;
		}
		List<Grown> all = new ArrayList<>();
		for (int j = 0; j < FLOWER.size(); j++) {
			Round round = FLOWER.get(j);
			double length = round.length * (.35 + .65 * open);
			double wide = round.wide * (.4 + .6 * open);
			double hot = .10 + .12 * j + Math.max(0, .5 - aw.sing);
			for (int i = 0; i < round.petals; i++) {
				double angle = (double) i / round.petals * TAU + j * .35 + aw.turned * round.speed;
				double steep = lerp(UPRIGHT, round.steep, open) + .04 * Math.sin(t * 1.7 + i * 2 + j);
				Vec3 out = new Vec3(Math.sin(angle), 0, -Math.cos(angle));
				Vec3 way = add(out.scale(Math.cos(steep)), UP, Math.sin(steep));
				Vec3 p = add(Pen.place(angle, round.out * open, .05), way, length);
				all.add(new Grown(p, unit(way.cross(out)).scale(wide), way.scale(length), hash(i * 3.1 + j), hot));
			}
		}
		all.sort(farFirst(Grown::p));
		for (Grown petal : all) {
			pen.quad(petal.p, petal.side, petal.tip, Light.NONE.fade(.62 * open), Pen.PETAL, petal.seed, petal.hot, 0);
		}
		pen.into(pen.lights, () -> pen.glow(Pen.place(0, 0, 1.5), 1.9 * open, Void.C8.fade(.34 * open), .1));
	}

	private void drifting() {
		if (aw.deco <= .02) {
			return;
		}
		double many = aw.deco * DRIFTING;
		for (int i = 0; i < many; i++) {
			double y = Mth.positiveModulo(hash(i * 5.3) * DRIFT_HIGH - t * (.42 + .4 * hash(i + 3)), DRIFT_HIGH);
			double angle = hash(i * 9.1) * TAU + t * (.10 + .08 * hash(i * 2)) + y * .16;
			Vec3 p = Pen.place(angle, 2.5 + 15 * Math.sqrt(hash(i * 3.3)), DRIFT_FROM + y);
			double turn = t * (.5 + hash(i)) + i;
			Vec3 way = unit(new Vec3(Math.sin(turn), .5 * Math.cos(turn * .7) - .3, Math.cos(turn)));
			double there = clamp(many - i) * .8 * ramp(y, 0, 1.6) * (1 - ramp(y, 10.4, DRIFT_HIGH)) * ramp(p.distanceTo(eye), 1, 3);
			petal(p, way, .9 * Math.sin(t * 1.1 + i * 2), .26, there, hash(i * 7.7), .05, false);
		}
	}

	/**
	 * A petal that shows its face to whoever looks.
	 *
	 * @param way where its tip points, and {@code roll} how far it is turned round that
	 * @param length half as long as it is
	 * @param hot how white it burns, and {@code calm} whether it is teal, because it can be struck back
	 */
	private void petal(Vec3 p, Vec3 way, double roll, double length, double there, double seed, double hot, boolean calm) {
		Vec3 side = unit(way.cross(eye.subtract(p)));
		Vec3 rolled = add(side.scale(Math.cos(roll)), unit(side.cross(way)), Math.sin(roll));
		pen.quad(p, rolled.scale(length / 2), way.scale(length), Light.NONE.fade(there), Pen.PETAL, seed, hot, calm ? 1 : 0);
	}
}
