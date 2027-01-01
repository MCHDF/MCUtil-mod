package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.chance;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;
import io.github.mchdf.mcutil.net.QueenActs;
import net.minecraft.world.phys.Vec3;

/** She awakens, and what she does then until her eye closes. All of it is thinner and sharper: blades, splitting ice, air that is torn. */
final class AwakeSounds extends Score {
	/** Seconds after an act began: she has drawn everything in, and bursts out; the black hole has swallowed all sound; the last of her is gone. */
	static final double HUSHED = 1.95;
	static final double BREAKS_OUT = 2.75;
	static final double SWALLOWED = 5.3;
	static final double GONE = 4.1;
	/** When she strikes she draws her blades back for so many seconds and thrusts them out then. */
	private static final double DRAWS_BACK = .62;
	/** So many seconds before it strikes, a star that comes down near somebody is heard. */
	private static final double STAR_RUSHES = .42;
	/** So many petals right where somebody stands are as many as there can be. */
	private static final double PETALS_DENSE = 5;

	private final Grains grains;
	private final Crowd blades = new Crowd(.11, .2, this::playBlade);
	private final Crowd stars = new Crowd(.09, .17, this::playStar);
	private final Steady lines;
	private final Steady stream;
	private final Steady breath;
	private final Steady below;
	private final Runner[] hands;
	/** How long ago she had struck a step ago, and how strongly. */
	private double sing = 9;
	private double force;

	AwakeSounds(Fight fight, Hall hall, Grains grains) {
		super(fight, hall);
		this.grains = grains;
		lines = new Steady(hall, Clip.SEAR, 1.6);
		stream = new Steady(hall, Clip.RAIN, 1.85);
		breath = new Steady(hall, Clip.SEAR, 1.6);
		below = new Steady(hall, Clip.ROLL, 1.9);
		hands = new Runner[] {new Runner(hall, .62), new Runner(hall, .78), new Runner(hall, .98)};
	}

	/** To be called at the end of every step. */
	void step(double dt) {
		thrust();
		blades.step(dt);
		stars.step(dt);
		lines.step();
		stream.step();
		breath.step();
		below.step();
		for (Runner hand : hands) {
			hand.step();
		}
	}

	void clear() {
		blades.clear();
		stars.clear();
	}

	// ---- total eclipse -----------------------------------------------------------------------------------------

	/** Her dress bursts, light after light goes out, the far ones first, and everything is drawn into her. Silence. Then she bursts out. */
	void awaken(double dt) {
		double a = fight.a;
		if (at(.04)) {
			hall.play(her(0, -4, 0), Clip.EXPLOSION, .7, .6).fade(1);
		}
		if (during(.3, HUSHED) && chance(9, dt)) {
			Vec3 lamp = round(lerp(15, 5, ramp(a, .15, HUSHED)), rnd(0, 6));
			grains.stone(lamp, 1);
		}
		if (during(.2, HUSHED)) {
			double on = ramp(a, .2, HUSHED);
			below.sound(dt, nearer(her(), 6), .5 * on * on, .6);
			breath.sound(dt, nearer(her(), 6), .22 * on * on * on, .8);
		}
		towards(HUSHED, Clip.CHARGING, nearer(her(), 8), Clip.CHARGE, .7, .86);
		towards(HUSHED, Clip.INHALING, nearer(her(), 8), Clip.INHALE, 1, .5);
		if (at(BREAKS_OUT)) {
			Vec3 at = nearer(her(), 6);
			hall.play(at, Clip.EXPLOSION, 1, .5).fade(2.4);
			hall.play(at, Clip.EXPLOSION, .8, .7).fade(1.4);
			hall.play(at, Clip.BLAST, 1, .8).fade(2);
			hall.play(at, Clip.SPLINTERS, .8, .95);
			hall.play(at, Clip.SHATTER, .7, 1);
			hall.play(at, Clip.SONIC_BOOM, .7, .7).fade(1.5);
			hall.hold(DEEP, Clip.FAR_THUNDER, 1, 1);
		}
	}

	/** A blade comes out and locks. */
	void blade(Vec3 at, double strength) {
		blades.add(at, strength * rnd(.7, 1));
	}

	private void playBlade(Vec3 at, double strength) {
		Vec3 nearer = nearer(at, 8);
		hall.play(nearer, Clip.LUNGE, strength * .85, rnd(1, 1.35));
		hall.play(nearer, Clip.SPEAR_HIT, strength * .6, rnd(1, 1.3));
	}

	/** She draws her blades back to strike with them. */
	void drawBack(Vec3 at, double strength) {
		if (fight.q.halo.open < .5) {
			return;
		}
		force = strength;
		hall.play(nearer(at, 9), Clip.INHALE, strength, 1.25);
		hall.play(nearer(at, 9), Clip.SPEAR, strength * .8, .6);
	}

	private void thrust() {
		double now = fight.aw.sing;
		if (sing < DRAWS_BACK && now >= DRAWS_BACK && now < DRAWS_BACK + Sounds.LATE && fight.act.awake() && fight.q.halo.open >= .5) {
			Vec3 at = nearer(her(), 9);
			hall.play(at, Clip.LUNGE, force * .9, .75);
			hall.play(at, Clip.SHOT, force * .45, .55);
			hall.play(at, Clip.SPEAR_HIT, force * .5, .7);
		}
		sing = now;
	}

	// ---- star, petals and rain -----------------------------------------------------------------------------------

	/** Light runs from crystal to crystal, and what it has drawn burns. */
	void star(double dt) {
		if (at(.1)) {
			hall.play(her(), Clip.SPEAR, .8, .6);
			hall.play(her(), Clip.FREEZE, .8, .7);
		}
		for (QueenActs.Figure figure : QueenActs.FIGURES) {
			if (at(figure.from() - .5)) {
				hall.play(FLOOR, Clip.HEAVE, .5, 1.3).fade(1.2);
			}
			if (during(figure.from(), figure.at() - .04)) {
				double on = ramp(fight.a, figure.from(), figure.at());
				lines.sound(dt, line(figure, 0), lerp(.03, .2, on * on), 1.1);
				if (chance(lerp(8, 18, on), dt)) {
					grains.cut(line(figure, rnd(-6, 6)), lerp(.7, 1, on));
				}
			}
			towards(figure.at(), Clip.CHARGING, FLOOR, Clip.CHARGE, .4, 1.55);
			if (at(figure.at())) {
				Vec3 at = line(figure, 0);
				hall.play(at, Clip.SEAR, .65, 1).fade(.9);
				hall.play(at, Clip.CRUNCH, .8, .7);
				hall.play(FLOOR, Clip.BLAST, .7, 1.1).fade(.9);
				hall.play(FLOOR, Clip.EXPLOSION, .45, .8).fade(1);
			}
		}
	}

	/** The place on the nearest line of a figure to whoever listens, or so many blocks along that line. */
	private Vec3 line(QueenActs.Figure figure, double along) {
		double x = fight.me.x - MIDDLE;
		double z = fight.me.z - MIDDLE;
		double far = QueenActs.RIM * Math.cos(Math.PI * figure.step() / QueenActs.HOURS);
		double best = 99;
		Vec3 at = FLOOR;
		for (int i = 0; i < QueenActs.HOURS; i++) {
			double angle = (i + figure.step() / 2.0) * Math.PI / 6 + figure.turn();
			double sin = Math.sin(angle);
			double cos = Math.cos(angle);
			double gap = x * sin - z * cos - far;
			if (Math.abs(gap) < best) {
				best = Math.abs(gap);
				at = new Vec3(fight.me.x - sin * gap + cos * along, .1, fight.me.z + cos * gap + sin * along);
			}
		}
		return at;
	}

	/** Petals of glass pour past: one stream, which swells while many of them pass where one stands, and single ones that brush by. */
	void petals(double dt) {
		if (fight.aw.petals.isEmpty()) {
			return;
		}
		double nearest = 99;
		double passing = 0;
		Vec3 at = FLOOR;
		for (Awake.Petal petal : fight.aw.petals) {
			double far = Math.hypot(petal.p.x - fight.me.x, petal.p.z - fight.me.z);
			if (far < nearest) {
				nearest = far;
				at = petal.p;
			}
			passing += 1 - ramp(far, .3, 2.2);
		}
		double dense = clamp(passing / PETALS_DENSE);
		double many = clamp(fight.aw.petals.size() / 60.0);
		stream.sound(dt, at, many * lerp(.35, 1, dense), 1.6);
		breath.sound(dt, at, many * lerp(.03, .3, dense), 1.6);
		if (chance(lerp(4, 16, dense), dt)) {
			grains.petal(about(at, 1), lerp(.4, 1, dense));
		}
	}

	/** A petal is struck and flies back to her. */
	void petalBack(Vec3 at) {
		hall.play(at, Clip.GUST, .6, rnd(1.1, 1.3));
		hall.play(at, Clip.PANE, .5, rnd(1.1, 1.4));
	}

	/** A petal breaks on somebody. */
	void petalHit(Vec3 at) {
		hall.play(at, Clip.CRUNCH, .6, rnd(1.1, 1.3));
		hall.play(at, Clip.FREEZE, .7, rnd(1, 1.2));
	}

	/** The stars that come down near whoever listens are heard before they strike. */
	void rain() {
		double step = Math.min(fight.a - fight.before, Sounds.LATE);
		for (Awake.Star star : fight.aw.stars) {
			double near = 1 - ramp(Math.hypot(star.x - fight.me.x, star.z - fight.me.z), 1, 5);
			if (near > 0 && star.left <= STAR_RUSHES && star.left + step > STAR_RUSHES) {
				hall.play(new Vec3(star.x, 4, star.z), Clip.SHOT, near, rnd(.8, 1)).fade(.5);
			}
		}
	}

	void starStrikes(Vec3 at) {
		stars.add(at, near(at));
	}

	private void playStar(Vec3 at, double strength) {
		hall.play(at, Clip.SPIKE, lerp(.25, 1, strength * strength), rnd(.8, 1.2));
		hall.play(at, Clip.PANE, lerp(.1, .5, strength * strength), rnd(.9, 1.3));
		if (strength > .5) {
			hall.play(at, Clip.CRUNCH, strength * .5, rnd(.8, 1));
		}
	}

	// ---- the black hole ----------------------------------------------------------------------------------------

	/** Her blades close, a hole opens and draws in everything, at last the sound itself, and bursts. */
	void horizon(double dt) {
		if (at(.1)) {
			hall.play(her(), Clip.STRIP, .8, .5);
			hall.play(nearer(her(), 9), Clip.SPEAR, .8, .5);
		}
		towards(1.0, Clip.SHUTTING, nearer(her(), 9), Clip.BOX_SHUT, .6, .6);
		if (at(1.0)) {
			hall.play(FLOOR.add(0, 4, 0), Clip.EXPLOSION, .5, .5).fade(1.6);
			hall.hold(DEEP, Clip.FAR_THUNDER, 1, .5);
		}
		towards(SWALLOWED, Clip.SWALLOWING, FLOOR, Clip.MAELSTROM, .7, .98);
		if (during(1.3, SWALLOWED)) {
			double on = ramp(fight.a, 1.3, SWALLOWED);
			below.sound(dt, FLOOR.add(0, 3, 0), lerp(.05, .6, on), .5);
			breath.sound(dt, FLOOR.add(0, 3, 0), lerp(.03, .2, on * on), .6);
		}
		if (at(QueenActs.BANG)) {
			Vec3 at = nearer(FLOOR.add(0, 2, 0), 4);
			hall.play(at, Clip.EXPLOSION, 1, .55).fade(2.2);
			hall.play(at, Clip.EXPLOSION, .7, .8).fade(1.2);
			hall.play(at, Clip.BLAST, 1, .7).fade(1.8);
			hall.play(at, Clip.SONIC_BOOM, .7, .6).fade(1.3);
			hall.play(at, Clip.CRUNCH, .8, .5);
		}
		towards(8.7, Clip.SHUTTING, FLOOR.add(0, 2, 0), Clip.BOX_SHUT, .6, .55);
		if (at(9.0)) {
			hall.play(nearer(her(), 9), Clip.BOX_OPEN, .5, .7);
		}
	}

	// ---- the three hands ---------------------------------------------------------------------------------------

	/** Each of the three hands is heard from where it is nearest, one deeper than the other. */
	void hands(double dt) {
		if (at(.3)) {
			hall.play(FLOOR, Clip.HEAVE, .9, 1.1).fade(1.6);
			hall.play(FLOOR, Clip.CRUNCH, .6, .6);
		}
		double up = QueenActs.handsUp(fight.a);
		for (int i = 0; i < hands.length && up > 0; i++) {
			double angle = QueenActs.hand(i, fight.a);
			double x = Math.sin(angle);
			double z = -Math.cos(angle);
			double along = clamp((fight.me.x - MIDDLE) * x + (fight.me.z - MIDDLE) * z, 1, QueenActs.handLong(i));
			Vec3 at = new Vec3(MIDDLE + x * along, .3, MIDDLE + z * along);
			hands[i].run(dt, at, Math.hypot(fight.me.x - at.x, fight.me.z - at.z), up * .7);
		}
		if (at(8.3)) {
			hall.play(FLOOR, Clip.RUBBLE, .5, .6);
			hall.hold(FLOOR, Clip.HEAVE, .5, 1);
		}
	}

	// ---- her end -----------------------------------------------------------------------------------------------

	/** The colours go back into her eye, it closes, and nothing is left but a point of light. */
	void sleep(double dt) {
		double a = fight.a;
		if (at(.1)) {
			hall.play(her(), Clip.STRIP, .8, .5);
			hall.hold(her(), Clip.HEAVE, .7, .7);
		}
		if (during(1, 3)) {
			double left = 1 - ramp(a, 1, 3);
			stream.sound(dt, mix(her(), FLOOR.add(0, 1, 0), left), .8 * left, 1.2);
		}
		towards(3.0, Clip.INHALING, her(), Clip.INHALE, 1, .5);
		towards(3.2, Clip.SHUTTING, nearer(her(), 10), Clip.BOX_SHUT, .8, .5);
		if (at(3.2)) {
			hall.play(nearer(her(), 10), Clip.EXPLOSION, .4, .5).fade(.8);
		}
		if (at(GONE)) {
			hall.play(her(), Clip.CREAKING_FREEZE, .4, 1.7);
		}
	}
}
