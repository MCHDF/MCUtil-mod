package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.fx.Batch;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4dc;
import org.joml.Vector3d;

/**
 * Writes pieces of her into a batch: bands, flat pieces, cubes and blades, four corners for each flat part. {@link Body#FLOATS}
 * says what a corner consists of.
 */
final class Glass {
	/**
	 * What all corners of a piece have in common.
	 *
	 * @param kind what it is made of, by the numbers in {@link Body}, and {@code id} which one it is: each crumbles in a pattern of its own
	 * @param rect its engraving: x, y, how wide and how high on her sheet
	 * @param lines which lines are shown, by when each of them is drawn; 1 is all of them
	 * @param light how much brighter they are than usual
	 * @param gone how far it has crumbled, 0 to 1
	 * @param within how much of the light of her heart it takes
	 */
	record Finish(int kind, int id, double[] rect, double lines, double light, double gone, double within) {
	}

	/** The sides of a cube of size 1 round nothing, two that face opposite ways one after the other. */
	static final List<Pane> CUBE = Pane.SIDES.stream().map(side -> Pane.of(AABB.ofSize(Vec3.ZERO, 1, 1, 1), side)).toList();

	private final Batch to;

	Glass(Batch to) {
		this.to = to;
	}

	void strip(Strip strip, Finish finish) {
		for (int i = 0; i + 1 < strip.p.length && to.room(); i++) {
			end(strip, i, -1, finish);
			end(strip, i, 1, finish);
			end(strip, i + 1, 1, finish);
			end(strip, i + 1, -1, finish);
		}
	}

	private void end(Strip strip, int i, int e, Finish finish) {
		double across = strip.half[i] * e;
		corner(add(strip.p[i], strip.side[i], across), strip.n[i], across, strip.half[i], strip.along[i], 0, finish);
	}

	/** A flat piece from one line to another as long, {@code half} to either side of its middle. */
	void flat(Vec3 from, Vec3 till, Vec3 side, Vec3 n, double half, Finish finish) {
		if (to.room()) {
			corner(add(from, side, -half), n, -half, half, 0, 0, finish);
			corner(add(from, side, half), n, half, half, 0, 0, finish);
			corner(add(till, side, half), n, half, half, 1, 0, finish);
			corner(add(till, side, -half), n, -half, half, 1, 0, finish);
		}
	}

	/** A flat piece by one corner and the two edges from there: {@code a} along the width of its engraving, {@code b} along its height. */
	void piece(Vec3 corner, Vec3 a, Vec3 b, Finish finish) {
		Vec3 middle = add(corner, a, .5);
		flat(middle, middle.add(b), unit(a), unit(b.cross(a)), a.length() / 2, finish);
	}

	/** A cube round the middle of {@code m}. {@code finish} says how each side of {@link #CUBE} is, by its number there. */
	void cube(Matrix4dc m, double size, IntFunction<Finish> finish) {
		Vec3 middle = new Vec3(m.m30(), m.m31(), m.m32());
		for (int i = 0; i < CUBE.size(); i++) {
			Pane side = CUBE.get(i);
			piece(middle.add(turned(m, side.corner(), size)), turned(m, side.a(), size), turned(m, side.b(), size), finish.apply(i));
		}
	}

	private static Vec3 turned(Matrix4dc m, Vec3 way, double length) {
		Vector3d v = m.transformDirection(way.x * length, way.y * length, way.z * length, new Vector3d());
		return new Vec3(v.x, v.y, v.z);
	}

	/** A blade: two long halves that meet on its ridge. */
	void blade(Blades.Piece blade, Finish finish) {
		List<Blades.Cut> cuts = blade.cuts();
		for (int e = -1; e < 2; e += 2) {
			Vec3 n = unit(add(blade.front(), blade.side(), e * Blades.RIDGE));
			for (int i = 0; i + 1 < cuts.size() && to.room(); i++) {
				ridge(cuts.get(i), n, finish);
				edge(cuts.get(i), e, n, finish);
				edge(cuts.get(i + 1), e, n, finish);
				ridge(cuts.get(i + 1), n, finish);
			}
		}
	}

	private void ridge(Blades.Cut cut, Vec3 n, Finish finish) {
		corner(cut.ridge(), n, 0, cut.half(), cut.along(), cut.out(), finish);
	}

	private void edge(Blades.Cut cut, int e, Vec3 n, Finish finish) {
		corner(e < 0 ? cut.left() : cut.right(), n, e * cut.half(), cut.half(), cut.edgeAlong(), cut.edgeOut(), finish);
	}

	private void corner(Vec3 p, Vec3 n, double across, double half, double along, double out, Finish finish) {
		to.put(p.x).put(p.y).put(p.z).put(n.x).put(n.y).put(n.z).put(across).put(half).put(along).put(out);
		for (double number : finish.rect) {
			to.put(number);
		}
		to.put(finish.lines).put(finish.light).put(finish.gone).put(finish.within).put(finish.kind).put(finish.id);
	}
}
