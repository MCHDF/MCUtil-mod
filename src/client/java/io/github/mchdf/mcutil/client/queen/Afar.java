package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.RAD;
import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.UP;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.queen.Pieces.Edges;
import io.github.mchdf.mcutil.client.queen.Pieces.Piece;
import io.github.mchdf.mcutil.client.queen.Pieces.Skin;
import io.github.mchdf.mcutil.net.QueenActs;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What floats far away: the twelve hours round the black sun, and cubes with engraved faces. One can see through all of it, so
 * the back of everything, which one sees from inside, comes before its front.
 */
final class Afar {
	/**
	 * A cube that slowly turns.
	 *
	 * @param round how far round the room it is from north, in degrees
	 * @param far how far from the middle of the room, and how {@code high}
	 * @param face its engraving; every other side has the third one after that
	 * @param lean how far it leans, and {@code towards} where
	 * @param turning how fast it turns, and how far it has {@code turned} already
	 */
	private record Cube(double round, double far, double high, double size, int face, double lean, double towards, double turning, double turned) {
	}

	/** The farthest first, because one sees them through the nearer ones. */
	private static final List<Cube> CUBES = List.of(
			new Cube(10, 70, 6, 5, 8, .6, .4, .03, .7),
			new Cube(163, 62, -13, 14, 1, .2, 2.8, .01, .9),
			new Cube(-13, 62, -9, 10, 4, .2, 3.0, .02, .4),
			new Cube(-60, 48, 34, 10, 3, .5, 1.8, -.02, .9),
			new Cube(28, 55, 18, 7, 3, .5, 4.0, -.035, .7),
			new Cube(15, 50, -13, 8, 5, .3, .6, -.022, 1.1),
			new Cube(-25, 46, 14, 8, 2, .42, 1.1, .03, .2),
			new Cube(141, 45, 6, 12, 0, .14, 5.4, .012, 1.2),
			new Cube(-131, 42, 8, 12, 8, .15, .9, .014, .3),
			new Cube(-8, 34, 25, 3, 7, .8, 1.2, .07, .2),
			new Cube(182, 40, 11, 10, 5, .25, .2, -.018, .5),
			new Cube(35, 22, 33, 7, 6, .6, 4.4, .03, .3),
			new Cube(79, 38, 11, 10, 2, .3, 3.6, .02, .6),
			new Cube(-76, 36, 15, 9, 6, .35, 5.0, .024, .1),
			new Cube(45, 31, 0, 12, 1, .13, 2.0, -.013, .9),
			new Cube(-116, 23, 17, 2.6, 2, .5, 5.2, -.05, .5),
			new Cube(109, 27, -7, 7, 4, .4, 1.4, -.03, .2),
			new Cube(-48, 27, 3, 11, 0, .16, .4, .016, .5),
			new Cube(-101, 25, -5, 8, 7, .2, 2.2, -.02, .8),
			new Cube(60, 18, 10, 2.4, 4, .7, 3.1, -.06, .4),
			new Cube(-36, 19, -7, 3, 1, .5, .6, .05, .1),
			new Cube(96, 17, 5, 2, 0, .6, 2.6, .05, .8));
	/** Cubes larger than this consist of three slabs that turn against each other. Here they are cut, as parts of their height. */
	private static final double LARGE = 6.5;
	private static final double[] SLABS = {0, .3, .7, 1};
	private static final double[] WHOLE = {0, 1};

	/** The way to the black sun, and which way is up there. The hours are placed as they look from the middle of the room. */
	private static final Vec3 SUNWARD = unit(new Vec3(0, .27, -1));
	private static final Vec3 SUN_UP = unit(add(UP, SUNWARD, -SUNWARD.y));
	private static final Vec3 SUN = add(new Vec3(QueenActs.MIDDLE, 1.6, QueenActs.MIDDLE), SUNWARD, 58);

	private final Pieces pieces;

	Afar(Pieces pieces) {
		this.pieces = pieces;
	}

	void build() {
		for (int i = 0; i < 12; i++) {
			hour(i);
		}
		CUBES.forEach(this::cube);
	}

	/** A slender crystal that points away from the sun. Every third one is longer. */
	private void hour(int i) {
		boolean large = i % 3 == 0;
		double tall = large ? 10 : 6;
		double wide = large ? 2 : 1.4;
		double angle = i / 12.0 * TAU;
		Vec3 out = add(new Vec3(Math.sin(angle), 0, 0), SUN_UP, Math.cos(angle));
		Vec3 side = out.cross(SUNWARD);
		Vec3 middle = add(SUN, out, large ? 25.4 : 24.6);
		int[] backAndFront = {Shell.HOUR_BACK, Shell.HOUR_FRONT};
		for (int what : backAndFront) {
			for (Vec3 n : List.of(SUNWARD, SUNWARD.reverse(), side, side.reverse())) {
				Pane pane = Pane.about(add(middle, n, wide / 2), out.cross(n).scale(wide), out.scale(-tall), n);
				pieces.pane(pane, new Piece(SUN, what, i, 0, 0, 0), Pieces.filling(pane, "pillar", Shell.BY_FAR), Edges.NONE);
			}
		}
		for (int what : backAndFront) {
			for (Vec3 n : List.of(out, out.reverse())) {
				Pane pane = Pane.about(add(middle, n, tall / 2), side.scale(wide), SUNWARD.scale(wide), n);
				pieces.pane(pane, new Piece(SUN, what, i, 0, 0, 0), Skin.PLAIN, Edges.OWN);
			}
		}
	}

	private void cube(Cube cube) {
		double angle = cube.round * RAD;
		Vec3 middle = new Vec3(QueenActs.MIDDLE + Math.sin(angle) * cube.far, cube.high, QueenActs.MIDDLE - Math.cos(angle) * cube.far);
		AABB box = AABB.ofSize(middle, cube.size, cube.size, cube.size);
		boolean large = cube.size > LARGE;
		double[] cuts = large ? SLABS : WHOLE;
		for (int what : new int[] {Shell.FAR_BACK, Shell.FAR_FRONT}) {
			for (int i = 1; i < cuts.length; i++) {
				AABB slab = box.setMinY(box.minY + cuts[i - 1] * cube.size).setMaxY(box.minY + cuts[i] * cube.size);
				Piece piece = new Piece(middle, large ? what + Shell.SLAB * i : what, cube.lean, cube.towards, cube.turning, cube.turned);
				for (Direction side : Pane.SIDES) {
					// By turns one engraving and the other. Between the slabs one sees the same above and below.
					boolean other = side.getAxisDirection() == Direction.AxisDirection.NEGATIVE || large && side == Direction.UP;
					Skin skin = Pieces.filling(Pane.of(box, side), "face" + (other ? (cube.face + 3) % 9 : cube.face), Shell.BY_FAR);
					pieces.pane(Pane.of(slab, side), piece, skin, Edges.NONE);
				}
			}
		}
	}
}
