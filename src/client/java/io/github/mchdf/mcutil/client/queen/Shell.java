package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.queen.Pieces.TEXELS;
import static io.github.mchdf.mcutil.client.queen.Pieces.spot;
import static io.github.mchdf.mcutil.net.QueenActs.HIGH;
import static io.github.mchdf.mcutil.net.QueenActs.MIDDLE;
import static io.github.mchdf.mcutil.net.QueenActs.PILLARS;
import static io.github.mchdf.mcutil.net.QueenActs.SIZE;
import static net.minecraft.core.Direction.DOWN;
import static net.minecraft.core.Direction.EAST;
import static net.minecraft.core.Direction.NORTH;
import static net.minecraft.core.Direction.SOUTH;
import static net.minecraft.core.Direction.UP;
import static net.minecraft.core.Direction.WEST;

import io.github.mchdf.mcutil.client.fx.Batch;
import io.github.mchdf.mcutil.client.queen.Pieces.Edges;
import io.github.mchdf.mcutil.client.queen.Pieces.Piece;
import io.github.mchdf.mcutil.client.queen.Pieces.Skin;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The room as pieces that can come apart: floor, walls, ceiling, pillars and the doorway, and beyond them the cubes far away
 * and the hours round the black sun. It never changes; the shader moves the pieces. The room's own blocks are not part of it.
 */
final class Shell {
	/**
	 * place 3, normal 3; its engraving 3: x and y on the sheet and whose turn it is to be drawn, or without an engraving x says when it is
	 * drawn; its edges 4: how far from the edges of its face in texels, and how large that is; the piece 4: its middle and what it is; the
	 * way 4: where it goes and when, or how it turns
	 */
	static final int FLOATS = 21;

	/**
	 * What a piece is: it stays; it comes loose from a wall, from the ceiling, or behind the doorway; a stone that floats above a
	 * pillar; back and front of a far cube; the key; the edge that nobody can pass; back and front of an hour.
	 */
	static final int STAYS = 0;
	static final int WALL = 1;
	static final int CEILING = 2;
	static final int HALL = 3;
	static final int STONE = 4;
	static final int FAR_BACK = 5;
	static final int FAR_FRONT = 6;
	static final int KEY = 7;
	static final int EDGE = 8;
	static final int HOUR_BACK = 9;
	static final int HOUR_FRONT = 10;
	/** Large far cubes turn in three slabs. This is added to what they are, once for the lowest slab and three times for the highest. */
	static final int SLAB = 20;

	/**
	 * Whose turn it is to be drawn: glass from the start; with the light of the floor, of the walls, of the ceiling, of the pillars, or
	 * of the doorway; with what is far away; with the key.
	 */
	static final int BY_NONE = 0;
	static final int BY_FLOOR = 1;
	static final int BY_WALLS = 2;
	static final int BY_CEILING = 3;
	static final int BY_PILLARS = 4;
	static final int BY_HALL = 5;
	static final int BY_FAR = 6;
	static final int BY_KEY = 7;

	/** The wall with the doorway in it, from here to there and so high, and where it ends. */
	private static final double DOOR_LEFT = 8;
	private static final double DOOR_RIGHT = 11;
	private static final double DOOR_HIGH = 3;
	private static final double OUTSIDE = SIZE + 1;
	/** How deep the way behind the doorway is. */
	private static final double HALL_DEEP = 2;
	/** The floor is the lid of a block, with a rim round it on which the walls stand. So wide is that block, and so high. */
	private static final double BLOCK = SIZE + 2;

	private static final Skin FLOOR = p -> spot("floor", p.x * TEXELS, p.z * TEXELS, BY_FLOOR);
	private static final Skin ROSE = p -> spot("ceil", p.x * TEXELS, p.z * TEXELS, BY_CEILING);
	/** Nothing is engraved in the doorway. x says when the light comes there: from the room outwards, and in the middle first. */
	private static final Skin DOORWAY = p -> new double[] {(p.z - SIZE) / 9 + (p.y + Math.abs(p.x - MIDDLE)) * .02, 0, BY_HALL};
	/**
	 * Nothing is engraved between the stones of a pillar either, and it is glass from the start. But the room has no pillars before their
	 * light has drawn them. So x says when that light comes to this height: it runs 118 texels upwards while {@link Space#grow} goes from 0
	 * to 1.
	 */
	private static final Skin BETWEEN = p -> new double[] {p.y * TEXELS / 118, 0, BY_NONE};
	/** The rim has its seams only where the block ends. */
	private static final Edges RIM = (p, _) -> new double[] {(p.x + 1) * TEXELS, (p.z + 1) * TEXELS, BLOCK * TEXELS, BLOCK * TEXELS};

	/** How wide the upright pieces of a wall are, by turns, and at which heights some of them are cut again. */
	private static final double[] WIDTHS = {2, 1, 3, 1, 2, 2, 1, 3, 1, 1, 2, 3, 1, 2, 1, 2};
	private static final double[][] CUTS = {{0, 3, HIGH}, {0, HIGH}, {0, 5, HIGH}, {0, 2, 5, HIGH}, {0, 4, HIGH}, {0, 2, HIGH}};
	/** How wide the bars of the ceiling are, one behind the other, and where each of them parts. */
	private static final double[] BARS = {1, 2, 1, 2, 3, 1, 2, 1, 1, 2, 2, 1, 2};
	private static final double[] PARTS = {9, 11, 8, 12, 7, 10, 6, 11, 9, 7, 12, 8, 10};

	private final Pieces pieces;

	private Shell(Pieces pieces) {
		this.pieces = pieces;
	}

	/** Puts all of it into the batch, and says how many corners at the beginning belong to what is solid; through the rest one can see. */
	static int build(Batch to) {
		Pieces pieces = new Pieces(to);
		Shell shell = new Shell(pieces);
		shell.ground();
		shell.frame();
		shell.pillars();
		shell.wall(NORTH);
		shell.wall(SOUTH);
		shell.wall(WEST);
		shell.wall(EAST);
		shell.ceiling();
		shell.hall();
		shell.key();
		int solid = to.vertices();
		new Afar(pieces).build();
		shell.edge();
		return solid;
	}

	// ---- boxes -------------------------------------------------------------------------------------------------------

	/** A whole box. Those of its sides that have no skin are plain. */
	private void box(AABB box, Piece piece, Map<Direction, Skin> skins) {
		sides(box, piece, Pane.SIDES, skins, Edges.OWN);
	}

	private static List<Direction> allBut(Direction side) {
		return Pane.SIDES.stream().filter(other -> other != side).toList();
	}

	/** Some sides of a box, block by block. So what touches has its corners at the same places, and nothing shines through in between. */
	private void sides(AABB box, Piece piece, List<Direction> sides, Map<Direction, Skin> skins, Edges edges) {
		for (Direction side : sides) {
			Pane whole = Pane.of(box, side);
			Skin skin = skins.getOrDefault(side, Skin.PLAIN);
			double[] x = cuts(box, Direction.Axis.X, side);
			double[] y = cuts(box, Direction.Axis.Y, side);
			double[] z = cuts(box, Direction.Axis.Z, side);
			for (int i = 1; i < x.length; i++) {
				for (int j = 1; j < y.length; j++) {
					for (int k = 1; k < z.length; k++) {
						AABB block = new AABB(x[i - 1], y[j - 1], z[k - 1], x[i], y[j], z[k]);
						pieces.pane(Pane.of(block, side), piece, skin, (p, _) -> edges.at(p, whole));
					}
				}
			}
		}
	}

	/** Where a side of a box is cut along an axis: at every block, and from left to right also in the middle, where the doorway's light is ahead. */
	private static double[] cuts(AABB box, Direction.Axis axis, Direction side) {
		double from = box.min(axis);
		double to = box.max(axis);
		if (axis == side.getAxis()) {
			return new double[] {from, to};
		}
		DoubleStream blocks = IntStream.rangeClosed((int) from, (int) to).asDoubleStream();
		boolean middle = axis == Direction.Axis.X && from < MIDDLE && to > MIDDLE;
		return (middle ? DoubleStream.concat(blocks, DoubleStream.of(MIDDLE)).sorted() : blocks).toArray();
	}

	// ---- what stays --------------------------------------------------------------------------------------------------

	private static Piece stays(AABB box) {
		return Piece.of(box, STAYS, 0, 0, 0, 0);
	}

	private void ground() {
		AABB floor = new AABB(0, -1, 0, SIZE, 0, SIZE);
		sides(floor, stays(floor), List.of(UP), Map.of(UP, FLOOR), Edges.NONE);
		rim(-1, -1, OUTSIDE, 0);
		rim(-1, SIZE, DOOR_LEFT, OUTSIDE);
		rim(DOOR_RIGHT, SIZE, OUTSIDE, OUTSIDE);
		rim(-1, 0, 0, SIZE);
		rim(SIZE, 0, OUTSIDE, SIZE);
		AABB block = new AABB(-1, -BLOCK, -1, OUTSIDE, 0, OUTSIDE);
		Skin wide = p -> spot("face0", (p.x + 1) / BLOCK * 96, (p.y + BLOCK) / BLOCK * 96, BY_FAR);
		Skin deep = p -> spot("face0", (p.z + 1) / BLOCK * 96, (p.y + BLOCK) / BLOCK * 96, BY_FAR);
		for (Direction side : List.of(NORTH, SOUTH, WEST, EAST)) {
			pieces.pane(Pane.of(block, side), stays(block), side.getAxis() == Direction.Axis.Z ? wide : deep, Edges.NONE);
		}
	}

	private void rim(double fromX, double fromZ, double toX, double toZ) {
		AABB box = new AABB(fromX, -1, fromZ, toX, 0, toZ);
		sides(box, stays(box), List.of(UP), Map.of(), RIM);
	}

	/** The frame of the doorway, and the ground in it. */
	private void frame() {
		Skin front = engraved(SOUTH);
		AABB left = new AABB(DOOR_LEFT - 1, 0, SIZE, DOOR_LEFT, DOOR_HIGH + 1, OUTSIDE);
		AABB right = new AABB(DOOR_RIGHT, 0, SIZE, DOOR_RIGHT + 1, DOOR_HIGH + 1, OUTSIDE);
		AABB lintel = new AABB(DOOR_LEFT, DOOR_HIGH, SIZE, DOOR_RIGHT, DOOR_HIGH + 1, OUTSIDE);
		AABB ground = new AABB(DOOR_LEFT, -1, SIZE, DOOR_RIGHT, 0, OUTSIDE);
		box(left, stays(left), Map.of(NORTH, front, EAST, DOORWAY));
		box(right, stays(right), Map.of(NORTH, front, WEST, DOORWAY));
		box(lintel, stays(lintel), Map.of(NORTH, front, DOWN, DOORWAY));
		sides(ground, stays(ground), List.of(UP), Map.of(UP, DOORWAY), RIM);
	}

	/** The lower part of each pillar stays. The three stones on it come loose and float above it. */
	private void pillars() {
		for (int i = 0; i < PILLARS.length; i++) {
			double x = PILLARS[i][0];
			double z = PILLARS[i][1];
			Skin wide = p -> spot("pillar", (p.x - x) * TEXELS, p.y * TEXELS, BY_PILLARS);
			Skin deep = p -> spot("pillar", (p.z - z) * TEXELS, p.y * TEXELS, BY_PILLARS);
			Map<Direction, Skin> skins = Map.of(NORTH, wide, SOUTH, wide, WEST, deep, EAST, deep, UP, BETWEEN, DOWN, BETWEEN);
			AABB foot = new AABB(x, 0, z, x + 1, 4, z + 1);
			sides(foot, stays(foot), allBut(DOWN), skins, Edges.OWN);
			for (int j = 0; j < 3; j++) {
				AABB stone = new AABB(x, 4 + j, z, x + 1, 5 + j, z + 1);
				double turning = (j % 2 == 0 ? .14 : -.11) * (i % 2 == 0 ? -1 : 1);
				box(stone, Piece.of(stone, STONE, (hash(i * 3 + j) - .5) * 1.6, turning, .22 + j * .34, 1.2 + i * .12 + j * .1), skins);
			}
		}
	}

	// ---- what comes loose --------------------------------------------------------------------------------------------

	/** The engraving of a wall. It begins on the left for whoever stands before it. */
	private static Skin engraved(Direction wall) {
		return p -> {
			double along = switch (wall) {
				case NORTH -> p.x;
				case SOUTH -> SIZE - p.x;
				case WEST -> SIZE - p.z;
				default -> p.z;
			};
			return spot("wall", along * TEXELS, p.y * TEXELS, BY_WALLS);
		};
	}

	/** Upright pieces side by side, some of them cut again. The corners of the room are pieces of the walls to the north and the south. */
	private void wall(Direction wall) {
		boolean corners = wall.getAxis() == Direction.Axis.Z;
		double from = corners ? -1 : 0;
		for (int i = 0; from < (corners ? OUTSIDE : SIZE); i++) {
			if (wall == SOUTH && from == DOOR_LEFT - 1) {
				panel(wall, from, 9, DOOR_HIGH + 1, HIGH);
				panel(wall, 9, 10, DOOR_HIGH + 1, HIGH);
				panel(wall, 10, DOOR_RIGHT + 1, DOOR_HIGH + 1, HIGH);
				from = DOOR_RIGHT + 1;
			}
			double till = Math.min(from + WIDTHS[(i * 5 + letter(wall)) % WIDTHS.length], nextEnd(wall, from));
			double[] cuts = CUTS[(int) (hash(i * 4.7 + letter(wall)) * CUTS.length)];
			for (int j = 1; j < cuts.length; j++) {
				panel(wall, from, till, cuts[j - 1], cuts[j]);
			}
			from = till;
		}
	}

	/** Where a piece that begins here has to end: at the corners of the room and at the frame of the doorway. */
	private static double nextEnd(Direction wall, double from) {
		if (from < 0) {
			return 0;
		}
		if (wall == SOUTH && from < DOOR_LEFT - 1) {
			return DOOR_LEFT - 1;
		}
		return from < SIZE ? SIZE : OUTSIDE;
	}

	/** The first letter of its name, by which every wall is cut in another way. */
	private static int letter(Direction wall) {
		return wall.name().charAt(0);
	}

	/** One piece of a wall. The side walls go first, then the one with the doorway; everywhere what is near the middle and high up. */
	private void panel(Direction wall, double from, double till, double low, double high) {
		boolean wide = wall.getAxis() == Direction.Axis.Z;
		double near = wall.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? -1 : SIZE;
		AABB box = wide ? new AABB(from, low, near, till, high, near + 1) : new AABB(near, low, from, near + 1, high, till);
		double aside = Math.abs((from + till) / 2 - MIDDLE);
		double first = switch (wall) {
			case NORTH -> 1.25 + aside * .045;
			case SOUTH -> .95 + aside * .03;
			default -> .55 + aside * .055;
		};
		double when = first + (HIGH - high) * .06 + hash(from * 3.3 + low * 7.1 + letter(wall)) * .16;
		Skin edge = p -> spot("pillar", ((wide ? p.z : p.x) - near) * TEXELS, p.y * TEXELS, BY_WALLS);
		Map<Direction, Skin> skins = new EnumMap<>(Direction.class);
		skins.put(wall.getClockWise(), edge);
		skins.put(wall.getCounterClockWise(), edge);
		if (from >= 0 && till <= SIZE) {
			skins.put(wall, engraved(wall));
			skins.put(wall.getOpposite(), engraved(wall));
		}
		box(box, Piece.of(box, WALL, wall.getStepX(), 0, wall.getStepZ(), when), skins);
	}

	/** Bars that meet along a jagged line and slide apart, first over the middle. The outer end of each follows a little later. */
	private void ceiling() {
		double from = -1;
		for (int i = 0; i < BARS.length; i++) {
			double till = from + BARS[i];
			double left = Math.max(1, PARTS[i] - 4 - i % 3);
			double right = Math.min(SIZE - 1, PARTS[i] + 4 + i % 3);
			double when = .02 + Math.abs((from + till) / 2 - MIDDLE) * .060 + hash(i * 2.3) * .10;
			bar(new AABB(-1, HIGH, from, left, HIGH + 1, till), -1, when + .10);
			bar(new AABB(left, HIGH, from, PARTS[i], HIGH + 1, till), -1, when);
			bar(new AABB(PARTS[i], HIGH, from, right, HIGH + 1, till), 1, when);
			bar(new AABB(right, HIGH, from, OUTSIDE, HIGH + 1, till), 1, when + .10);
			from = till;
		}
	}

	private void bar(AABB box, int way, double when) {
		AABB room = new AABB(0, 0, 0, SIZE, HIGH + 1, SIZE);
		AABB inside = box.intersect(room);
		Piece piece = Piece.of(box, CEILING, way, 0, 0, when);
		if (inside.equals(box)) {
			box(box, piece, Map.of(DOWN, ROSE, UP, ROSE));
			return;
		}
		// Only what lies over the room is engraved; what lies on the walls is plain glass.
		sides(box, piece, allBut(DOWN), Map.of(), Edges.OWN);
		if (box.intersects(room)) {
			sides(inside, piece, List.of(DOWN), Map.of(DOWN, ROSE), Edges.OWN);
		}
	}

	/** The way behind the doorway, closed at its end. That end goes first, and then one sees through the doorway what is outside. */
	private void hall() {
		double end = OUTSIDE + HALL_DEEP;
		AABB left = new AABB(DOOR_LEFT - 1, 0, OUTSIDE, DOOR_LEFT, DOOR_HIGH, end);
		AABB right = new AABB(DOOR_RIGHT, 0, OUTSIDE, DOOR_RIGHT + 1, DOOR_HIGH, end);
		AABB top = new AABB(DOOR_LEFT - 1, DOOR_HIGH, OUTSIDE, DOOR_RIGHT + 1, DOOR_HIGH + 1, end);
		AABB ground = new AABB(DOOR_LEFT, -1, OUTSIDE, DOOR_RIGHT, 0, end);
		AABB back = new AABB(DOOR_LEFT, 0, end, DOOR_RIGHT, DOOR_HIGH, end + 1);
		box(left, Piece.of(left, HALL, -.8, 0, .6, 1.15), Map.of(EAST, DOORWAY));
		box(right, Piece.of(right, HALL, .8, 0, .6, 1.20), Map.of(WEST, DOORWAY));
		Piece roof = Piece.of(top, HALL, 0, .5, .9, 1.05);
		sides(top, roof, allBut(DOWN), Map.of(), Edges.OWN);
		sides(top.setMinX(DOOR_LEFT).setMaxX(DOOR_RIGHT), roof, List.of(DOWN), Map.of(DOWN, DOORWAY), Edges.OWN);
		box(ground, Piece.of(ground, HALL, 0, -.6, .9, 1.27), Map.of(UP, DOORWAY));
		box(back, Piece.of(back, HALL, 0, 0, 1, .5), Map.of(NORTH, DOORWAY));
	}

	// ---- what comes and goes -----------------------------------------------------------------------------------------

	/** The small cube that opens the room. It is built round nothing at all, and the shader puts it where it is. */
	private void key() {
		AABB cube = AABB.ofSize(Vec3.ZERO, 1, 1, 1);
		Piece piece = Piece.of(cube, KEY, 0, 0, 0, 0);
		for (Direction side : Pane.SIDES) {
			Pane pane = Pane.of(cube, side);
			pieces.pane(pane, piece, Pieces.filling(pane, "face1", BY_KEY), Edges.NONE);
		}
	}

	/** Glass in the air round the floor, which one sees only close by. */
	private void edge() {
		Vec3 middle = new Vec3(MIDDLE, 0, MIDDLE);
		Vec3 high = new Vec3(0, 3.4, 0);
		for (Direction inwards : List.of(SOUTH, NORTH, EAST, WEST)) {
			Vec3 n = inwards.getUnitVec3();
			Vec3 along = inwards.getCounterClockWise().getUnitVec3().scale(SIZE);
			Pane pane = Pane.about(add(add(middle, n, -MIDDLE), high, .5), along, high, n);
			pieces.pane(pane, new Piece(middle, EDGE, 0, 0, 0, 0), Skin.PLAIN, Edges.OWN);
		}
	}
}
