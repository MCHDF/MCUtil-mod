package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.UP;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.net.QueenActs;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * The light that comes with the white void: round her eye, and in the room by what she does then. {@link PetalLights} has the
 * petals. Looks from {@link Pen#PETAL} on are given no colour, only how much of them there is.
 */
final class AwakeLights {
	/**
	 * A ring of the astrolabe round her eye.
	 *
	 * @param size against the ring that holds the blades
	 * @param lean how far it leans to the side
	 * @param away how far it leans away from whoever stands below, so that they look through it
	 * @param kind which marks are on it, and {@code marks} how many
	 * @param wide half its breadth in blocks
	 */
	private record Hoop(double size, double lean, double away, double speed, int kind, int marks, double wide) {
	}

	private static final List<Hoop> ASTROLABE = List.of(new Hoop(1.02, .42, -.62, .30, 0, 60, .256), new Hoop(1.16, -.55, -.95, -.21, 1, 36, .272),
			new Hoop(1.32, .20, -.40, .14, 2, 48, .208));
	/** So large is her eye on the card with the ring that holds the blades. */
	private static final double EYE_ON_CARD = .26;
	/** She gathers light for so many seconds before the blades are thrust out. */
	private static final double GATHERS = .62;
	/** The axis of the disc round the black hole. */
	private static final Vec3 AXIS = unit(new Vec3(.22, .95, .20));
	/** The way back up to where a star comes from. */
	private static final Vec3 BACK = unit(new Vec3(-.30, 1, -.42));
	/** A star is seen for the last seconds of its fall, and the flower of light it leaves for so many. */
	private static final double STAR_SEEN = .55;
	private static final double BLOOMS = .8;
	/** The walls of the burst: how far from the middle they begin, how fast they run, half as high as they are, and which plumes they have. */
	private static final double[][] BURST = {{3.2, 15.5, 3.4, 0}, {3.0, 11.5, 2.4, 3}, {2.9, 8, 1.6, 7}};
	/** Half as wide as each hand is near the middle. */
	private static final double[] HAND_WIDE = {.62, .50, .34};

	private final Fight fight;
	private final Queen q;
	private final Awake aw;
	private final double t;
	private final Fight.Head head;
	/** How large she is against what is written here. */
	private final double size;
	private final Pen pen;
	private final Eyes eyes;

	private AwakeLights(Fight fight, Pen pen) {
		this.fight = fight;
		q = fight.q;
		aw = fight.aw;
		t = fight.t;
		head = fight.head();
		size = head.r() / Blades.SIZE;
		this.pen = pen;
		eyes = pen.eyes();
	}

	static void draw(Fight fight, Pen pen) {
		if (!fight.aw.on) {
			return;
		}
		AwakeLights lights = new AwakeLights(fight, pen);
		pen.into(pen.over, lights::diamond);
		if (fight.aw.r > 0 && fight.q.halo.open > .001) {
			lights.halo();
			lights.blades();
			pen.into(pen.back, lights::astrolabe);
		}
		pen.into(pen.front, lights::curtains);
		pen.into(pen.front, () -> PetalLights.draw(fight, pen));
		pen.into(pen.back, lights::farRain);
		lights.calmPlace();
		pen.into(pen.front, lights::stars);
		lights.disc();
		pen.into(pen.front, lights::burst);
		lights.hands();
	}

	// ---- round her eye ---------------------------------------------------------------------------------------

	/** The last light on the rim of the eclipse. */
	private void diamond() {
		double k = aw.bead;
		if (k <= 0) {
			return;
		}
		Vec3 p = add(add(head.p(), eyes.right(), head.r() * .74), eyes.up(), head.r() * .68);
		double flicker = 1 + .08 * Math.sin(t * 9);
		pen.glow(p, (.5 + 2.6 * k * k) * flicker, Void.C9.fade(k), 1);
		double[][] rays = {{1, 0, 4.6}, {0, 1, 4.6}, {.7, .7, 2.0}, {.7, -.7, 2.0}};
		for (double[] ray : rays) {
			Vec3 way = add(eyes.right().scale(ray[0]), eyes.up(), ray[1]);
			pen.quad(p, way.scale(ray[2] * k * k * flicker), unit(eyes.ahead().cross(way)).scale(.10 + .06 * k), Void.C9.fade(k), Pen.STREAK, 0, 0, 0);
		}
	}

	/** The ring that holds the blades, on a card behind them, and the same mirrored in the floor. */
	private void halo() {
		Queen.Halo halo = q.halo;
		double s = head.r() / EYE_ON_CARD;
		double turn = Blades.ringAt(fight);
		Vec3 p = add(head.p(), unit(head.p().subtract(eyes.at())), .9);
		pen.into(pen.back, () -> pen.facing(p, s, Light.NONE.fade(1), Pen.HALO, halo.open, turn, halo.charge));
		pen.into(pen.glass, () -> pen.quad(p.multiply(1, -1, 1), eyes.right().multiply(s, -s, s), eyes.up().multiply(s, -s, s), Light.NONE.fade(1), Pen.HALO,
				halo.open, turn, halo.charge));
	}

	/**
	 * The light on the points of the blades, one after the other, and the streak each leaves when it is drawn. These are only
	 * thin lines, because a round glow would make the points blunt.
	 */
	private void blades() {
		for (Blades.Piece blade : Blades.pieces(fight, head, eyes)) {
			Vec3 p = blade.point();
			Vec3 up = blade.up();
			Vec3 side = unit(up.cross(eyes.at().subtract(p)));
			double s = size * (blade.is().great() ? 1 : .72);
			double u = blade.is().u();
			if (u < 1) {
				double k = Math.pow(Math.sin(u * Math.PI), .7);
				pen.quad(add(p, up, -1.2 * s), up.scale((2.2 + 3.4 * u) * s), side.scale(.26 * s), Void.C9.fade(k), Pen.STREAK, 0, 0, 0);
				glint(p, up, side, s, 1.5, k);
			} else {
				double turn = t * .30 - (double) blade.is().i() / Blades.COUNT;
				double passes = Math.max(0, 1 - (turn - Math.floor(turn)) * 5);
				double thrust = aw.sing < GATHERS ? 0 : Math.exp(-(aw.sing - GATHERS) * 4);
				double k = Math.min(1, passes + .5 * ramp(q.halo.charge, .7, .93) + thrust);
				if (k > .03) {
					glint(p, up, side, s, .8 + 1.5 * k, k);
				}
			}
		}
	}

	/** Two crossed lines on the point of a blade, the longer one along it. */
	private void glint(Vec3 p, Vec3 up, Vec3 side, double s, double length, double k) {
		Light c = Void.C9.fade(k);
		pen.quad(p, up.scale(length * s), side.scale(.17 * s), c, Pen.STREAK, 0, 0, 0);
		pen.quad(p, side.scale(length * s * .42), up.scale(.15 * s), c, Pen.STREAK, 0, 0, 0);
	}

	/** Three rings that turn round her eye; one after the other they widen as the blades open. */
	private void astrolabe() {
		for (int i = 0; i < ASTROLABE.size(); i++) {
			Hoop hoop = ASTROLABE.get(i);
			double r = head.r() / EYE_ON_CARD * hoop.size * ease(ramp(q.halo.open, .3 + i * .12, .8 + i * .1));
			if (r <= 0) {
				return;
			}
			double angle = t * hoop.speed + i * 2;
			Vec3 up = unit(new Vec3(Math.sin(hoop.lean + angle * .4) * .8, Math.cos(hoop.lean), hoop.away));
			Vec3 x = unit(up.cross(new Vec3(Math.cos(angle), Math.sin(angle) * .3, .9)));
			pen.ribbon(Pen.circle(head.p(), x, up.cross(x), r, 72), hoop.wide * size, Light.NONE.fade(.85), Pen.RING, hoop.marks, t * hoop.speed * .3, hoop.kind, null);
		}
	}

	/** The disc round the black hole. It is drawn behind her, and the half that is nearer than she is once more before her. */
	private void disc() {
		double hole = q.hole;
		if (hole <= 0) {
			return;
		}
		Vec3 x = unit(AXIS.cross(new Vec3(0, .2, 1)));
		Vec3 y = AXIS.cross(x);
		double r = head.r() * 3.1 * hole;
		pen.into(pen.back, () -> pen.quad(head.p(), x.scale(r), y.scale(r), Light.NONE.fade(1), Pen.DISC, hole, t * 1.2, .34));
		Vec3 toEye = eyes.at().subtract(head.p());
		Vec3 near = unit(add(toEye, AXIS, -toEye.dot(AXIS)));
		Vec3 side = unit(AXIS.cross(near));
		Vec3[] corners = {side.reverse(), side, side.add(near), near.subtract(side)};
		double[] at = new double[8];
		for (int i = 0; i < 4; i++) {
			at[i * 2] = corners[i].dot(x);
			at[i * 2 + 1] = corners[i].dot(y);
			corners[i] = add(head.p(), corners[i], r);
		}
		pen.into(pen.front, () -> pen.corners(corners, at, Light.NONE.fade(1), Pen.DISC, hole, t * 1.2, .34, AXIS));
	}

	// ---- in the room -----------------------------------------------------------------------------------------

	/** When a star between the crystals burns, light stands up from each of its lines. */
	private void curtains() {
		for (Awake.Burn burn : aw.burns) {
			double up = burn.age < .22 ? burn.age / .22 : 1 + ramp(burn.age, .45, 1.3);
			// From one crystal to the one opposite there is only one line, whichever of the two one begins at.
			int lines = burn.step == 6 ? 6 : 12;
			for (int i = 0; i < lines; i++) {
				Vec3 from = new Vec3(QueenActs.rimX(i, burn.turn), 1.5, QueenActs.rimZ(i, burn.turn));
				Vec3 to = new Vec3(QueenActs.rimX(i + burn.step, burn.turn), 1.5, QueenActs.rimZ(i + burn.step, burn.turn));
				pen.ribbon(List.of(from, to), 1.5, Light.NONE.fade(.62), Pen.WALL, from.distanceTo(to), up, i + .37, UP);
			}
		}
	}

	/** While stars come down in the room they do so far behind it as well. */
	private void farRain() {
		if (aw.rain <= .02) {
			return;
		}
		for (int i = 0; i < 26; i++) {
			double times = t / (1.5 + 1.3 * hash(i * 3.1)) + hash(i * 7.7);
			double n = Math.floor(times);
			double u = times - n;
			double out = 17 + 34 * hash(i * 4.3 + n);
			Vec3 p = add(Pen.place(hash(i * 1.9 + n * .37) * TAU, out, -16), BACK, (1 - u) * 52);
			falling(p, 5 + 5 * hash(i), .30 + out * .010, aw.rain * ramp(u, 0, .12) * (1 - ramp(u, .86, 1)) * .9, hash(i * 5.5), .35);
		}
	}

	/**
	 * The stars that come down in the room, and a flower of light where each has struck. Right before somebody's eyes there is nothing of
	 * them, or a few huge texels would be all that is to be seen by whoever is struck.
	 */
	private void stars() {
		for (Awake.Star star : aw.stars) {
			if (star.left > 0 && star.left < STAR_SEEN) {
				double u = 1 - star.left / STAR_SEEN;
				Vec3 p = add(new Vec3(star.x, .15, star.z), BACK, (1 - u) * 19);
				double length = 3.2 + 2.6 * u;
				falling(p, length, .30, ramp(u, 0, .25) * ramp(eyes.from(p, BACK, length), .6, 1.6), star.seed, .6 + .4 * u);
			} else if (star.age > 0 && star.age < BLOOMS) {
				double s = 1.25 + star.age * .7;
				Vec3 p = new Vec3(star.x, .15 + s * .55, star.z);
				pen.facing(p, s, Light.NONE.fade(ramp(p.distanceTo(eyes.at()), s * .5, s)), Pen.BLOOM, star.age / BLOOMS, star.slot % 2 == 0 ? 12 : 8, star.seed);
			}
		}
	}

	/** A star at p on its way down, and behind it its tail. */
	private void falling(Vec3 p, double length, double wide, double there, double seed, double hot) {
		List<Vec3> tail = List.of(p, add(p, BACK, length * .33), add(p, BACK, length * .66), add(p, BACK, length));
		pen.ribbon(tail, wide, Light.NONE.fade(there), Pen.TAIL, seed, hot, 0, null);
	}

	/** Where one is safe from the black hole: a low wall of teal light, and motes that rise inside. */
	private void calmPlace() {
		double r = fight.floor.pit[1];
		if (r <= .05) {
			return;
		}
		pen.ribbon(Pen.circle(Pen.place(0, 0, .42), r, 64), .42, Void.calm(.66, .34 * (.75 + .25 * Math.sin(t * 5))), Pen.BAND, .8, 0, 0, UP);
		pen.ribbon(Pen.circle(Pen.place(0, 0, .06), r, 64), .06, Void.calm(.93, .9), Pen.BAND, 1.2, 0, 0, UP);
		for (int i = 0; i < 22; i++) {
			double u = (t * (.22 + .2 * hash(i)) + hash(i * 3)) % 1;
			Vec3 p = Pen.place(hash(i * 7) * TAU, r * Math.sqrt(hash(i * 5)), u * 2.4);
			pen.facing(p, .035, Void.calm(.9, Math.sin(u * Math.PI) * .8), Pen.MOTE, 1, .5, 0);
		}
	}

	/** The end of the black hole: walls of light run outwards, one behind the other. */
	private void burst() {
		double left = 1 - ramp(aw.blast, .5, 1.35);
		if (aw.blast < 0 || left <= 0) {
			return;
		}
		for (double[] wall : BURST) {
			pen.ribbon(Pen.circle(Pen.place(0, 0, wall[2]), wall[0] + wall[1] * aw.blast, 80), wall[2], Light.NONE.fade(left), Pen.BLAST, left, wall[3], 0, UP);
		}
	}

	/** The three hands: each a blade of light on the floor with a low curtain on it, and fainter ones where it has just been. */
	private void hands() {
		double[] clock = fight.floor.clock;
		for (int i = 0; i < HAND_WIDE.length; i++) {
			double angle = clock[i * 4];
			double up = clock[i * 4 + 2];
			double length = clock[i * 4 + 3];
			if (up <= 0) {
				continue;
			}
			double wide = HAND_WIDE[i];
			Light c = Void.C8.fade(up * .42);
			Vec3 middle = Pen.place(0, 0, .05);
			Vec3 tip = Pen.place(angle, length, .06);
			Vec3 across = new Vec3(Math.cos(angle), 0, Math.sin(angle));
			pen.ribbon(List.of(middle, Pen.place(angle, length / 2, .05), tip), u -> wide * (1 - .55 * u), u -> c, Pen.BAND, .8, 0, 0, across);
			pen.ribbon(List.of(middle, tip), wide * .30, Void.C9.fade(up * .62), Pen.BAND, 1.1, 0, 0, across);
			pen.glow(Pen.place(angle, length, .3), .6, Void.C9.fade(up * .5), .4);
			double behind = QueenActs.handSpeed(i) * .055;
			double seed = i + 40.5;
			pen.into(pen.front, () -> {
				curtain(angle, .6, length, .34, up * .8, seed);
				for (int j = 1; j < 5; j++) {
					curtain(angle - behind * j, .9, length, .22, up * .42 * (1 - j / 5.0), seed);
				}
			});
		}
	}

	/** Light that stands on the floor along a hand, twice as high as {@code half}. */
	private void curtain(double angle, double from, double to, double half, double there, double seed) {
		pen.ribbon(List.of(Pen.place(angle, from, half), Pen.place(angle, to, half)), half, Light.NONE.fade(there), Pen.WALL, to, .98, seed, UP);
	}
}
