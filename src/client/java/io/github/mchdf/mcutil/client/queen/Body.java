package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.UP;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.fx.Batch;
import io.github.mchdf.mcutil.client.queen.Glass.Finish;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;

/**
 * Builds her out of flat pieces of glass, anew for every picture: dress, bodice, collar, crown, blades, heart, hands, box,
 * splinters and veils.
 */
final class Body {
	/**
	 * place 3, normal 3; on the piece 4: how far to the side, half as wide there, how far along 0 to 1, and for blades how
	 * far from her middle; the engraving 4: x, y, wide, high; state 4: which lines are shown, light besides, how far it has
	 * crumbled, how much of her inner light it takes; kind 2: what it is and which one
	 */
	static final int FLOATS = 20;
	/** What a piece is made of: glass of the dress, crystal, heart, hand, wall of the box, veil, blade. */
	static final int GLASS = 0;
	static final int CRYSTAL = 1;
	static final int HEART = 2;
	static final int HAND = 3;
	static final int BOX = 4;
	static final int VEIL = 5;
	static final int BLADE = 6;

	/**
	 * Which lines are shown: all of them. The other two say besides that a piece keeps the old teal in the white void, where a heart comes
	 * out darker than a crystal.
	 */
	private static final double ALL = 1;
	private static final double CALM = 2;
	private static final double CALM_HEART = 3;

	/** Every piece has a number of its own; here each kind begins. The blades count from 0, and the splinters bring theirs. */
	private static final int FIRST_PLATE = 1;
	private static final int FIRST_RIB = 50;
	private static final int FIRST_FIN = 60;
	private static final int FIRST_CRYSTAL = 80;
	private static final int FIRST_HEART = 100;
	private static final int FIRST_HAND = 110;
	private static final int FIRST_VEIL = 130;
	private static final int FIRST_WALL = 140;
	private static final int LID = 146;

	/** Where her engravings stand, by their number. */
	private static final double[][] PLATE = Shape.PLATES.stream().map(plate -> Engraving.rect(plate.name())).toArray(double[][]::new);
	private static final double[][] TIERS = rects("tier", 3);
	private static final double[][] FINS = rects("fin", 2);
	private static final double[][] HOURS = rects("hour", 12);
	private static final double[][] HEARTS = rects("heart", 2);
	private static final double[][] HANDS = rects("hand", 2);
	private static final double[][] VEILS = rects("veil", 2);
	private static final double[][] WALLS = rects("box", 2);
	/** Which of the tiers' engravings each rib of the bodice has. */
	private static final int[] RIBS = {0, 2, 1, 0, 1, 2, 0};

	/** Upwards on the sky, there where the black sun stands. */
	private static final Vec3 SKY_UP = unit(add(UP, Shape.SKY, -Shape.SKY.y));
	/** How large each of the small cubes is that a hand consists of. */
	private static final double FINGER = .30;

	private final Glass glass;
	private final Fight fight;
	private final Queen q;
	private final Eyes eyes;
	private final double t;
	private final double sway;
	private final Fight.Head head;

	private Body(Glass glass, Fight fight, Eyes eyes) {
		this.glass = glass;
		this.fight = fight;
		this.eyes = eyes;
		q = fight.q;
		t = fight.t;
		sway = fight.sway();
		head = fight.head();
	}

	private static double[][] rects(String name, int n) {
		double[][] rects = new double[n][];
		for (int i = 0; i < n; i++) {
			rects[i] = Engraving.rect(name + i);
		}
		return rects;
	}

	/**
	 * Puts everything she consists of now into {@code solid}, and her veils, which one sees through, into {@code veil}. Her
	 * heart and her hands know where they are from then on.
	 */
	static void build(Batch solid, Batch veil, Fight fight, Eyes eyes) {
		Body body = new Body(new Glass(solid), fight, eyes);
		body.dress();
		body.bodice();
		body.collar();
		body.crown();
		body.blades();
		body.heart();
		body.hands();
		body.box();
		body.splinters();
		body.veils(new Glass(veil));
	}

	// ---- what she wears ------------------------------------------------------------------------------------------

	private void dress() {
		for (int i = 0; i < q.gown.length; i++) {
			Queen.Plate now = q.gown[i];
			if (now.u <= 0 || now.off >= 1) {
				continue;
			}
			Shape.Plate plate = Shape.PLATES.get(i);
			Strip strip = hung(plate);
			Vec3 middle = strip.p[plate.rows() / 2];
			if (now.u < 1) {
				come(strip, middle, plate, i, ease(now.u));
			}
			if (now.off > 0) {
				fall(strip, middle, plate, i, now.off);
			}
			double light = (now.u < 1 ? .25 * now.u : 0) + now.hot;
			double gone = now.off > 0 ? clamp(now.off * 1.25 - .12) : 0;
			glass.strip(strip, new Finish(GLASS, FIRST_PLATE + i, PLATE[i], ALL, light, gone, 1));
		}
	}

	/** A plate in its place. Further down it spreads, sways, and lags behind when she moves and turns. */
	private Strip hung(Shape.Plate plate) {
		int rows = plate.rows();
		Strip strip = new Strip(rows + 1);
		double swing = sway * (.045 * Math.sin(t * 1.15 + plate.angle() * 2) + .030 * Math.sin(t * .72 + plate.angle() * 5 + plate.tier()));
		double length = 0;
		for (int i = 0; i <= rows; i++) {
			double v = (double) i / rows;
			double low = v * v;
			double r = lerp(plate.topR(), plate.hemR(), .30 * v + .70 * Math.pow(v, plate.curve())) * (1 + q.spread * v * .55 + swing * low);
			double y = lerp(plate.topY(), plate.hemY(), Math.pow(v, .92)) + q.spread * low * 1.3;
			double angle = plate.angle() + q.spin - q.twist * low;
			double sin = Math.sin(angle);
			double cos = Math.cos(angle);
			Vec3 p = new Vec3(sin * r + q.lag[0] * low, y, cos * r + q.lag[1] * low);
			if (i > 0) {
				length += p.distanceTo(strip.p[i - 1]);
			}
			strip.line(i, p, new Vec3(cos, 0, -sin), Math.max(plate.top(), Math.PI * r / plate.of() * plate.fill()), length);
		}
		// The engraving goes by the way over the glass, so that it is nowhere drawn out.
		for (int i = 0; i <= rows; i++) {
			strip.along[i] /= length;
		}
		strip.face(true);
		strip.into(fight);
		return strip;
	}

	/** On its way to her, {@code u} of it done: whirling round her, out of the dark. */
	private void come(Strip strip, Vec3 middle, Shape.Plate plate, int i, double u) {
		double v = 1 - u;
		double angle = plate.angle() + v * 2.6 + q.turn;
		double far = 3 + v * v * 20;
		Vec3 out = new Vec3(q.x + Math.sin(angle) * far, 2 + hash(i) * 11 * v + middle.y * u, q.z + Math.cos(angle) * far);
		Vec3 axis = unit(new Vec3(hash(i + 3) - .5, hash(i + 5) - .5, hash(i + 8) - .5));
		strip.carry(middle, mix(out, middle, Math.pow(u, 1.6)), axis, v * v * 5.5, 1);
	}

	/** Broken off, {@code u} of the way until there is nothing left of it. */
	private void fall(Strip strip, Vec3 middle, Shape.Plate plate, int i, double u) {
		Vec3 out = fight.way(new Vec3(Math.sin(plate.angle()), .35, Math.cos(plate.angle())));
		Vec3 axis = unit(new Vec3(hash(i + 2) - .5, .2, hash(i + 6) - .5));
		strip.carry(middle, add(middle, out, u * 3.4).add(0, -u * u * 2.4, 0), axis, u * 2.6, 1 - u * .25);
	}

	/** Narrow at the waist, and open before her heart. */
	private void bodice() {
		int rows = 4;
		for (Shape.Rib rib : Shape.BODICE) {
			double u = ease(q.fins * 2.2 - Math.abs(rib.i() - 3) * .12);
			if (u <= 0) {
				continue;
			}
			double sin = Math.sin(rib.angle());
			double cos = Math.cos(rib.angle());
			double tall = 1.30 + .28 * Math.abs(Math.sin(rib.angle() / 2));
			Strip strip = new Strip(rows + 1);
			for (int i = 0; i <= rows; i++) {
				double v = (double) i / rows;
				double r = .36 + .50 * Math.pow(v, 1.25) * (.94 + .06 * u);
				strip.line(i, new Vec3(sin * r, 4.36 + tall * v * u, cos * r * .82), new Vec3(cos, 0, -sin), Math.PI * r / 8.2, 1 - v);
			}
			strip.face(false);
			strip.into(fight);
			glass.strip(strip, new Finish(GLASS, FIRST_RIB + rib.i(), TIERS[RIBS[rib.i()]], ALL, 0, (1 - u) * .8, 1));
		}
	}

	/** A fan of fins behind her head. */
	private void collar() {
		int rows = 4;
		double wide = 1 + q.collar * .10;
		for (Shape.Fin fin : Shape.FAN) {
			double u = ease(q.fins * 1.9 - .35 - fin.i() * .13);
			if (u <= 0) {
				continue;
			}
			double angle = fin.angle() * (.35 + .65 * u) * wide + sway * .018 * Math.sin(t * .9 + fin.i() * .9);
			double sin = Math.sin(angle);
			double cos = Math.cos(angle);
			double length = fin.length() * (.4 + .6 * u) * wide;
			Strip strip = new Strip(rows + 1);
			for (int i = 0; i <= rows; i++) {
				double v = (double) i / rows;
				double out = .35 + length * v;
				double back = -.42 - .10 * fin.i() - .55 * v + .75 * v * v + q.collar * .35 * v * v;
				strip.line(i, new Vec3(sin * out, 5.35 + cos * out, back), new Vec3(cos, -sin, 0), .40, v);
			}
			strip.face(false);
			strip.into(fight);
			int id = FIRST_FIN + fin.i() * 2 + (fin.side() > 0 ? 1 : 0);
			glass.strip(strip, new Finish(GLASS, id, FINS[fin.i() % 2], ALL, -.15 + q.collar * .14, (1 - u) * .8, .22));
		}
	}

	// ---- the crystals of the twelve hours -------------------------------------------------------------------------

	private void crown() {
		Vec3[] frame = Blades.frame(head.p(), eyes);
		for (int i = 0; i < q.crown.length; i++) {
			Queen.Crystal c = q.crown[i];
			switch (c.at) {
				case SKY, GONE -> {
				}
				case FLY, CROWN -> worn(i, c, frame);
				default -> {
					// Whoever it has struck stands within it, and would see nothing but its glare.
					double left = (1 - c.gone) * ramp(eyes.from(c.p, c.d, c.tall), .4, .7);
					crystal(c.p, c.d, c.s, c.tall, c.wide, finish(i, c.calm ? CALM : ALL, c.hot, 1 - left));
				}
			}
		}
	}

	private static Finish finish(int hour, double lines, double light, double gone) {
		return new Finish(CRYSTAL, FIRST_CRYSTAL + hour, HOURS[hour], lines, light, gone, 1);
	}

	/** One in her crown or on its way there. Once she has awakened they are a ring round her eye instead, upright before whoever looks. */
	private void worn(int i, Queen.Crystal c, Vec3[] frame) {
		Shape.Hour hour = Shape.CROWN.get(i);
		// Every third hour is a large one, but not in the crown itself.
		boolean large = i % 3 == 0;
		double size = head.r() / Shape.EYE_R;
		double angle = lerp(hour.angle(), (i + .5) / 12 * TAU - Math.PI + q.wheel, c.wheel);
		double idle = sway * .03 * Math.sin(t * 1.3 + i * 1.7) * (1 - c.wheel);
		double far = (1.42 + idle) * lerp(1, 1.40 + .06 * q.halo.charge, c.wheel) * size;
		Vec3 right = unit(mix(fight.way(new Vec3(1, 0, 0)), frame[0], c.wheel));
		Vec3 above = unit(mix(UP, frame[1], c.wheel));
		Vec3 front = unit(mix(fight.way(new Vec3(0, 0, 1)), frame[2], c.wheel));
		Vec3 out = add(right.scale(Math.sin(angle)), above, Math.cos(angle));
		Vec3 p = add(add(head.p(), out, far), front, -.30);
		Vec3 up = unit(out);
		Vec3 side = unit(up.cross(front));
		double tall = lerp(hour.length(), large ? .36 : .26, c.wheel) * size;
		double wide = lerp(.19, large ? .075 : .055, c.wheel) * size;
		if (c.u < 1) {
			double u = ease(c.u);
			double at = i / 12.0 * TAU + .26;
			Vec3 away = add(new Vec3(Math.sin(at), 0, 0), SKY_UP, Math.cos(at));
			Vec3 from = add(add(fight.eye, Shape.SKY, 24), away, large ? 8.5 : 9.2);
			p = mix(from, p, Math.pow(u, 1.4)).add(0, Math.sin(u * Math.PI) * 1.5, 0);
			up = unit(mix(away, up, u));
			side = unit(up.cross(fight.way(new Vec3(0, 0, 1))));
			tall = lerp(large ? 4.1 : 2.5, tall, u);
			wide = lerp(large ? .41 : .29, wide, u);
		}
		crystal(p, up, side, tall, wide, finish(i, ALL, lerp(-.08, .30, c.wheel) + c.hot, 0));
	}

	/** Two pieces that go through each other crosswise, from the foot upwards. */
	private void crystal(Vec3 foot, Vec3 up, Vec3 side, double tall, double wide, Finish finish) {
		Vec3 point = add(foot, up, tall);
		Vec3 front = unit(side.cross(up));
		glass.flat(foot, point, side, front, wide, finish);
		glass.flat(foot, point, front, side, wide, finish);
	}

	// ---- awake -----------------------------------------------------------------------------------------------------

	private void blades() {
		if (q.halo.open <= .001) {
			return;
		}
		for (Blades.Piece blade : Blades.pieces(fight, head, eyes)) {
			// They have no engraving; so many texels wide and high they are.
			double[] texels = {0, 0, Math.max(4, blade.wide() * 32), Math.max(8, blade.tall() * 16)};
			glass.blade(blade, new Finish(BLADE, blade.is().i(), texels, ALL, .55 * (1 - blade.is().u()) + q.flash * .5, 0, 1));
		}
	}

	// ---- heart and hands ---------------------------------------------------------------------------------------------

	/** A cube on one of its corners that turns: small in her breast, larger when it lies bare. */
	private void heart() {
		Queen.Heart heart = q.heart;
		if (heart.u <= 0 || heart.gone >= 1) {
			return;
		}
		double u = ease(heart.u);
		Vec3 home = heart.at != null ? heart.at : fight.world(Shape.HEART);
		Vec3 p = mix(heart.from, home, u).add(0, Math.sin(u * Math.PI) * 2.2, 0);
		double beat = 1 + .05 * Math.sin(t * 2.2);
		double alone = heart.at != null ? 1.15 * heart.grow : 1;
		double size = lerp(.56, .50 + .34 * heart.bare, u) * beat * alone * (1 - heart.gone);
		q.heartP = p;
		Matrix4d m = new Matrix4d().translate(p.x, p.y, p.z).rotateY(q.turn + t * .9).rotateX(.62).rotateZ(.62);
		glass.cube(m, size, side -> new Finish(HEART, FIRST_HEART, HEARTS[side % 2], heart.calm ? CALM_HEART : ALL, heart.hurt * .5, 0, 1));
	}

	private void hands() {
		for (int i = 0; i < q.hands.length; i++) {
			Queen.Hand hand = q.hands[i];
			if (hand.u <= 0) {
				continue;
			}
			int e = i * 2 - 1;
			double u = ease(hand.u);
			Vec3 home = fight.world(hand(i).add(0, sway * .10 * Math.sin(t * 1.1 + i * 2), 0));
			Vec3 p = mix(home.add(fight.way(new Vec3(e * 9, 5, -4))), home, u);
			hand.p = p;
			double turn = q.turn + hand.roll + (1 - u) * 5 + e * .5 + sway * .15 * Math.sin(t * .6 + i);
			fingers(i, hand.open, new Matrix4d().translate(p.x, p.y, p.z).rotateY(turn).rotateX(.30 + (1 - u) * 3));
		}
	}

	/** Where a hand hangs, in her own space. */
	private Vec3 hand(int i) {
		double[] reach = q.hands[i].reach;
		return new Vec3((i * 2 - 1) * (2.15 + reach[0]), 3.55 + reach[1], 1.35 + reach[2]);
	}

	/** A hand is a cube of eight small ones that come apart. Together they show its engraving on each side, and inside they are like the heart. */
	private void fingers(int i, double open, Matrix4d hand) {
		for (int j = 0; j < 8; j++) {
			Vec3 corner = new Vec3((j & 1) != 0 ? 1 : -1, (j & 2) != 0 ? 1 : -1, (j & 4) != 0 ? 1 : -1);
			double gap = FINGER / 2 + open * .26;
			Matrix4d m = new Matrix4d(hand).rotateY(corner.y * open * 1.1).translate(corner.x * gap, corner.y * gap * (1 + open * .5), corner.z * gap)
					.rotateY(open * corner.x * corner.z * .6);
			int id = FIRST_HAND + i * 8 + j;
			glass.cube(m, FINGER, side -> new Finish(HAND, id, quarter(i, Glass.CUBE.get(side), corner), ALL, open * .25, 0, 1));
		}
	}

	private static double[] quarter(int i, Pane side, Vec3 corner) {
		if (side.n().dot(corner) < 0) {
			return HEARTS[1];
		}
		double[] all = HANDS[i];
		double wide = all[2] / 2;
		double high = all[3] / 2;
		return new double[] {all[0] + (side.a().dot(corner) > 0 ? wide : 0), all[1] + (side.b().dot(corner) > 0 ? high : 0), wide, high};
	}

	// ---- what flies about ----------------------------------------------------------------------------------------------

	/** The box that closes round somebody: four walls that fold up from the floor, and a lid that slides over them. */
	private void box() {
		Queen.Box box = q.box;
		if (box == null) {
			return;
		}
		double size = box.size;
		double half = size / 2;
		for (int i = 0; i < box.up.length; i++) {
			double u = box.up[i];
			if (u <= 0) {
				continue;
			}
			// Towards the doorway, to the right, towards her, to the left.
			int x = i % 2 == 0 ? 0 : 2 - i;
			int z = i % 2 == 0 ? 1 - i : 0;
			double angle = ease(u) * Math.PI / 2;
			// It grows out of the floor before it stands up.
			double flat = Math.cos(angle) * size * Math.min(1, u * 3);
			Vec3 up = new Vec3(x * flat, Math.sin(angle) * size, z * flat);
			Vec3 across = new Vec3(z * size, 0, -x * size);
			Vec3 foot = new Vec3(box.x + x * half, .02, box.z + z * half);
			glass.piece(add(foot, across, -.5).add(up), across, up.scale(-1), wall(box, FIRST_WALL + i, WALLS[i % 2]));
		}
		if (box.lid > 0) {
			double back = (1 - ease(box.lid)) * size * 1.6;
			glass.piece(new Vec3(box.x - half, size, box.z - half - back), new Vec3(size, 0, 0), new Vec3(0, 0, size), wall(box, LID, WALLS[0]));
		}
	}

	private static Finish wall(Queen.Box box, int id, double[] rect) {
		return new Finish(BOX, id, rect, ALL, box.hot, box.gone, .35);
	}

	private void splinters() {
		for (Queen.Shard shard : q.shards) {
			double u = shard.age / shard.life;
			double angle = shard.age * shard.spin;
			double sin = Math.sin(angle);
			double cos = Math.cos(angle);
			Vec3 a = Strip.turned(shard.a, shard.axis, sin, cos);
			Vec3 b = Strip.turned(shard.b, shard.axis, sin, cos);
			double gone = u < .35 ? 0 : (u - .35) * 1.55;
			glass.piece(add(add(shard.at, a, -.5), b, -.5), a, b, new Finish(GLASS, shard.id, shard.rect, ALL, .3 * (1 - u), gone, .6));
		}
	}

	// ---- veils ---------------------------------------------------------------------------------------------------------

	/** On each side one from the shoulder over the hand, and one behind her as a train. */
	private void veils(Glass veil) {
		if (q.veil <= 0) {
			return;
		}
		for (int i = 0; i < 2; i++) {
			int e = i * 2 - 1;
			Vec3 hand = hand(i);
			double one = sway * Math.sin(t * .8 + i);
			double other = sway * Math.sin(t * .65 + 1 + i * 2);
			Vec3[] sleeve = {new Vec3(e * .55, 6.05, -.25), new Vec3(e * 1.45, 5.65, .05), hand.add(0, .35, 0),
					hand.add(e * .55, -1.35, -.9 + one * .15), hand.add(e * (.75 + other * .2), -2.9, -2.1 + one * .3)};
			veil(veil, sleeve, .42, 1.05, new Vec3(e * .25, .2, 1), VEILS[i]);
			Vec3[] train = {new Vec3(e * .5, 6.3, -.75), new Vec3(e * 1.35, 5.1, -1.35), new Vec3(e * 2.1, 3.3, -1.9 + one * .1),
					new Vec3(e * (3.1 + other * .15), 1.5, -2.7 + other * .2), new Vec3(e * (4.3 + one * .25), .35, -3.9 + one * .3)};
			veil(veil, train, .55, 1.35, new Vec3(0, .3, 1), VEILS[1 - i]);
		}
	}

	/**
	 * A veil along a smooth line through these points, as much of it as there is.
	 *
	 * @param top half as wide at the beginning, and {@code hem} at the end
	 * @param front about where it faces
	 */
	private void veil(Glass veil, Vec3[] points, double top, double hem, Vec3 front, double[] rect) {
		int rows = 10;
		Strip strip = new Strip(rows + 1);
		for (int i = 0; i <= rows; i++) {
			double v = (double) i / rows * q.veil;
			strip.line(i, through(points, v * (points.length - 1)), Vec3.ZERO, lerp(top, hem, v), v);
		}
		for (int i = 0; i <= rows; i++) {
			strip.side[i] = unit(strip.way(i).cross(front));
		}
		strip.face(false);
		strip.into(fight);
		veil.strip(strip, new Finish(VEIL, FIRST_VEIL, rect, ALL, .10, 0, .95 * clamp(q.light * 4)));
	}

	/** A place on a smooth line through all points; it is at each of them when {@code at} is its number. */
	private static Vec3 through(Vec3[] points, double at) {
		int i = Math.min(points.length - 2, (int) at);
		double u = at - i;
		double uu = u * u;
		double uuu = uu * u;
		Vec3 before = points[Math.max(0, i - 1)].scale(.5 * (-u + 2 * uu - uuu));
		Vec3 one = add(before, points[i], .5 * (2 - 5 * uu + 3 * uuu));
		Vec3 two = add(one, points[i + 1], .5 * (u + 4 * uu - 3 * uuu));
		return add(two, points[Math.min(points.length - 1, i + 2)], .5 * (-uu + uuu));
	}
}
