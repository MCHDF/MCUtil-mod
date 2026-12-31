package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.fx.Batch;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.net.QueenActs;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Draws light into her room, counted in the room's blocks and with the helpers the design has. It writes corners into batches
 * and leaves it to {@link Painter} what becomes of them.
 *
 * <p>The looks go by the design's numbers: 0 to 16 are those of {@link io.github.mchdf.mcutil.client.fx.Style}, {@link #BAND},
 * {@link #CURTAIN} and {@link #MOTE} are light of the void, and those from {@link #PETAL} on belong to the white void and
 * have to go into one of its own batches, with {@link #into}. They take their colours from the ramp themselves; of the colour
 * given for them only {@code a} counts.
 */
final class Pen {
	/** Three of the engine's own: a stream of energy, a line with thin ends, and mist. */
	static final int ENERGY = Style.ENERGY.ordinal();
	static final int STREAK = Style.STREAK.ordinal();
	static final int MIST = Style.MIST.ordinal();
	/** A soft band, and a curtain of light with rays in it ({@code a} how bright, {@code q} which one). */
	static final int BAND = 21;
	static final int CURTAIN = 22;
	/** A small square of dust; {@code b} is how much of it glows round it. */
	static final int MOTE = 23;
	/** The white void's: petal, curtain between crystals, falling star, flower where one has struck, halo, ring of the astrolabe, disc round the black hole, wall of its end. */
	static final int PETAL = 30;
	static final int WALL = 31;
	static final int TAIL = 32;
	static final int BLOOM = 33;
	static final int HALO = 34;
	static final int RING = 35;
	static final int DISC = 36;
	static final int BLAST = 37;
	/** place 3, uv 2, colour 4, style 4, normal 3 */
	static final int FLOATS = 16;

	/** Ordinary light, and what lies over everything. */
	final Batch lights = new Batch(FLOATS);
	final Batch over = new Batch(FLOATS);
	/** The white void's: behind her head, mirrored in the floor, and before everything. */
	final Batch back = new Batch(FLOATS);
	final Batch glass = new Batch(FLOATS);
	final Batch front = new Batch(FLOATS);
	private final Batch[] all = {lights, over, back, glass, front};
	private Batch to = lights;
	private Eyes eyes;

	/** Begins a new picture. */
	void begin(Eyes eyes) {
		this.eyes = eyes;
		to = lights;
		for (Batch batch : all) {
			batch.clear();
		}
	}

	Eyes eyes() {
		return eyes;
	}

	void close() {
		for (Batch batch : all) {
			batch.close();
		}
	}

	/** Draws something into another batch than {@link #lights}. */
	void into(Batch batch, Runnable what) {
		Batch before = to;
		to = batch;
		what.run();
		to = before;
	}

	/** A place so far from the middle of the room and so high; {@code angle} 0 is away from the doorway and grows to the right. */
	static Vec3 place(double angle, double out, double y) {
		return new Vec3(QueenActs.MIDDLE + Math.sin(angle) * out, y, QueenActs.MIDDLE - Math.cos(angle) * out);
	}

	/** The points of a level circle, for a ribbon of {@code n} pieces. */
	static List<Vec3> circle(Vec3 middle, double r, int n) {
		return circle(middle, new Vec3(1, 0, 0), new Vec3(0, 0, 1), r, n);
	}

	/** The points of a circle in the plane of x and y. */
	static List<Vec3> circle(Vec3 middle, Vec3 x, Vec3 y, double r, int n) {
		List<Vec3> points = new ArrayList<>(n + 1);
		for (int i = 0; i <= n; i++) {
			double angle = (double) i / n * TAU;
			points.add(add(add(middle, x, Math.cos(angle) * r), y, Math.sin(angle) * r));
		}
		return points;
	}

	/** Any four-cornered piece: its middle, and from there to the middle of its right and its upper edge. */
	void quad(Vec3 o, Vec3 a, Vec3 b, Light c, int style, double p, double q, double r) {
		quad(o, a, b, c, style, p, q, r, eyes.ahead());
	}

	void quad(Vec3 o, Vec3 a, Vec3 b, Light c, int style, double p, double q, double r, Vec3 n) {
		if (c.a() > 0 && to.room()) {
			vert(o.x - a.x - b.x, o.y - a.y - b.y, o.z - a.z - b.z, -1, -1, c, style, p, q, r, n);
			vert(o.x + a.x - b.x, o.y + a.y - b.y, o.z + a.z - b.z, 1, -1, c, style, p, q, r, n);
			vert(o.x + a.x + b.x, o.y + a.y + b.y, o.z + a.z + b.z, 1, 1, c, style, p, q, r, n);
			vert(o.x - a.x + b.x, o.y - a.y + b.y, o.z - a.z + b.z, -1, 1, c, style, p, q, r, n);
		}
	}

	/** Four corners with their own places on the picture: {@code at} holds u and v of each. */
	void corners(Vec3[] p, double[] at, Light c, int style, double a, double b, double q, Vec3 n) {
		if (c.a() > 0 && to.room()) {
			for (int i = 0; i < 4; i++) {
				vert(p[i].x, p[i].y, p[i].z, at[i * 2], at[i * 2 + 1], c, style, a, b, q, n);
			}
		}
	}

	private void vert(double x, double y, double z, double u, double v, Light c, int style, double a, double b, double q, Vec3 n) {
		to.put(x).put(y).put(z).put(u).put(v).put(c.r()).put(c.g()).put(c.b()).put(c.a()).put(style).put(a).put(b).put(q).put(n.x).put(n.y).put(n.z);
	}

	/** Something that always shows its face: a quad of the picture's own directions, {@code s} from its middle to its edges. */
	void facing(Vec3 p, double s, Light c, int style, double a, double b, double q) {
		quad(p, eyes.right().scale(s), eyes.up().scale(s), c, style, a, b, q);
	}

	/** A round glow of radius s; {@code core} 0 leaves out its bright middle. */
	void glow(Vec3 p, double s, Light c, double core) {
		facing(p, s, c, 0, core, 0, 0);
	}

	/** A line of light with thin ends, reaching {@code len} from p both ways along d. */
	void streak(Vec3 p, Vec3 d, double len, double wide, Light c) {
		quad(p, unit(d).scale(len), unit(d.cross(eyes.at().subtract(p))).scale(wide), c, 7, 0, 0, 0);
	}

	/** Something flat of radius r on the floor. */
	void flat(Vec3 p, double r, Light c, int style, double a, double b, double q) {
		quad(p, new Vec3(r, 0, 0), new Vec3(0, 0, -r), c, style, a, b, q, new Vec3(0, 1, 0));
	}

	void ribbon(List<Vec3> points, double wide, Light c, int style, double a, double b, double q, @Nullable Vec3 side) {
		ribbon(points, u -> wide, u -> c, style, a, b, q, side);
	}

	/**
	 * A band along these points. Half its width and its colour may change along it; both get 0 at the first point and 1 at the
	 * last. Its width lies along {@code side}, or without one so that it always shows its broad side.
	 */
	void ribbon(List<Vec3> points, DoubleUnaryOperator wide, DoubleFunction<Light> c, int style, double a, double b, double q, @Nullable Vec3 side) {
		int n = points.size();
		Vec3 left = null;
		Vec3 right = null;
		Light color = null;
		for (int i = 0; i < n && n > 1; i++) {
			Vec3 p = points.get(i);
			double u = (double) i / (n - 1);
			Vec3 s = side != null ? side : unit(points.get(Math.min(n - 1, i + 1)).subtract(points.get(Math.max(0, i - 1))).cross(eyes.at().subtract(p)));
			double w = wide.applyAsDouble(u);
			Vec3 l = add(p, s, -w);
			Vec3 r = add(p, s, w);
			Light k = c.apply(u);
			if (color != null && (k.a() > 0 || color.a() > 0) && to.room()) {
				double v = (double) (i - 1) / (n - 1);
				Vec3 f = eyes.ahead();
				vert(left.x, left.y, left.z, v, -1, color, style, a, b, q, f);
				vert(l.x, l.y, l.z, u, -1, k, style, a, b, q, f);
				vert(r.x, r.y, r.z, u, 1, k, style, a, b, q, f);
				vert(right.x, right.y, right.z, v, 1, color, style, a, b, q, f);
			}
			left = l;
			right = r;
			color = k;
		}
	}
}
