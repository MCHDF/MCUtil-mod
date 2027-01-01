package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** The star of eight blades round the awakened eye: four great ones and four small ones between them, of the same glass as her dress. */
final class Blades {
	static final int COUNT = 8;
	/** Every other one is a great one. */
	private static final int EVERY = 2;
	/** Where they begin, in blocks from her middle, and how far they reach out from there. */
	private static final double ROOT = 4.45;
	private static final double LONG = 6.2;
	private static final double SHORT = 3.5;
	/** Half as wide at the shoulder. */
	private static final double WIDE = .98;
	private static final double SLIM = .64;
	/** How far the ridge stands out, against the width. */
	static final double RIDGE = .55;
	/** How far the points come forward, how much shorter the lower ones are, and how far behind her eye all of them hang. */
	private static final double LEAN = .09;
	private static final double CROWN = .36;
	private static final double BACK = .40;
	/**
	 * Its outline: how far along, how wide there, and how far along its edge is there. A short point towards the eye, a hard
	 * shoulder, and two long hollow edges to the point outside.
	 */
	private static final double[][] OUTLINE = {{0, 0, 0}, {.09, .40, .09}, {.20, 1, .175}, {.24, .87, .25}, {.44, .56, .44}, {.67, .28, .67}, {.87, .09, .87}, {1, 0, 1}};
	/** Her awakened eye has this radius; everything is written for it. */
	static final double SIZE = 2.3;

	/** Where one stands now: its angle round her, 0 upright, how far it has come out, and how long and half as wide it is. */
	record Blade(int i, double angle, double u, boolean great, double tall, double wide) {
	}

	/**
	 * One cut through a blade: on its ridge and on both edges.
	 *
	 * @param along how far along the ridge, and the edges are at {@code edgeAlong}
	 * @param half half as wide
	 * @param out how far from her middle, and the edges at {@code edgeOut}
	 */
	record Cut(double along, double edgeAlong, double half, double out, double edgeOut, Vec3 ridge, Vec3 left, Vec3 right) {
	}

	/** A blade in the room: which way it points, its side and its front. */
	record Piece(Blade is, Vec3 up, Vec3 side, Vec3 front, double tall, double wide, List<Cut> cuts) {
		Vec3 point() {
			return cuts.getLast().ridge;
		}
	}

	private Blades() {
	}

	/** All eight. She draws them back while she gathers light, and thrusts them out when she strikes. */
	static Blade[] at(Fight fight) {
		Queen q = fight.q;
		double sing = fight.aw.sing;
		q.halo.stab = (sing < .62 ? -.42 * ease(sing / .62) : 1.25 * Math.exp(-(sing - .62) * 5.2) * Math.cos((sing - .62) * 8.5)) * fight.sway();
		Blade[] all = new Blade[COUNT];
		for (int i = 0; i < COUNT; i++) {
			double turn = (i - COUNT / 2.0 + q.halo.first * COUNT / 4.0 + .32) / COUNT;
			double at = turn - Math.floor(turn);
			double angle = i / (double) COUNT * TAU + Math.PI / 12 - Math.PI + q.wheel;
			boolean great = i % EVERY == 0;
			double high = lerp(1 - CROWN, 1, Math.pow(.5 + .5 * Math.cos(angle), .85));
			all[i] = new Blade(i, angle, clamp((q.halo.open - .06 - .56 * at) / .20), great, (great ? LONG : SHORT) * lerp(1, high, great ? 1 : .6), great ? WIDE : SLIM);
		}
		return all;
	}

	/** How far the ring has turned; the light that draws it begins at the great blade that is nearest to the top. */
	static double ringAt(Fight fight) {
		return Math.PI / 12 + fight.q.wheel - fight.q.halo.first * TAU / 4;
	}

	/** The upright plane that faces whoever looks: to the right, up, and towards them. Right below her, where up means nothing, it goes by their own right hand. */
	static Vec3[] frame(Vec3 head, Eyes eyes) {
		Vec3 front = unit(eyes.at().subtract(head));
		double k = clamp((Math.abs(front.y) - .80) / .16);
		Vec3 right = new Vec3(0, 1, 0).cross(front);
		if (k > 0) {
			right = add(right.scale(1 - k), add(eyes.right(), front, -eyes.right().dot(front)), k);
		}
		right = unit(right);
		return new Vec3[] {right, front.cross(right), front};
	}

	/** The shapes of those that have come out. */
	static List<Piece> pieces(Fight fight, Fight.Head head, Eyes eyes) {
		Vec3[] frame = frame(head.p(), eyes);
		Vec3 front = frame[2];
		double size = head.r() / SIZE;
		double sway = fight.sway();
		double pixel = eyes.pixel() * .62;
		List<Piece> all = new ArrayList<>();
		for (Blade b : at(fight)) {
			if (b.u <= 0) {
				continue;
			}
			double w = b.u - 1;
			double back = 1 + 2.2 * w * w * w + 1.2 * w * w;
			double sin = Math.sin(b.angle);
			double cos = Math.cos(b.angle);
			Vec3 out = add(frame[0].scale(sin), frame[1], cos);
			Vec3 side0 = add(frame[0].scale(cos), frame[1], -sin);
			double roll = (1 - ease(b.u)) * Math.PI * 1.1 + sway * .16 * Math.sin(fight.t * .9 + b.i * 1.9);
			Vec3 up = unit(add(out, front, LEAN));
			Vec3 front0 = unit(add(front, out, -LEAN));
			Vec3 side = add(side0.scale(Math.cos(roll)), front0, Math.sin(roll));
			Vec3 face = add(front0.scale(Math.cos(roll)), side0, -Math.sin(roll));
			double tall = b.tall * size;
			double wide = b.wide * size;
			double root = (lerp(-.4 - b.tall * .55, ROOT, back) + fight.q.halo.stab * (b.great ? 1 : .6)) * size;
			Vec3 foot = add(add(head.p(), out, root), front, -BACK * size);
			// Never thinner than a pixel, or their points would flicker.
			double thin = foot.distanceTo(eyes.at()) * pixel;
			List<Cut> cuts = new ArrayList<>(OUTLINE.length);
			for (double[] o : OUTLINE) {
				double half = Math.max(o[1] * wide, thin);
				Vec3 edge = add(foot, up, o[2] * tall);
				cuts.add(new Cut(o[0], o[2], half, root + o[0] * tall, root + o[2] * tall, add(add(foot, up, o[0] * tall), face, RIDGE * o[1] * wide),
						add(edge, side, -half), add(edge, side, half)));
			}
			all.add(new Piece(b, up, side, face, tall, wide, cuts));
		}
		return all;
	}
}
