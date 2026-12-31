package io.github.mchdf.mcutil.client.queen;

import io.github.mchdf.mcutil.client.fx.Batch;
import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Writes the panes that the room and everything round it consist of into a batch. {@link Shell#FLOATS} says what a corner is. */
final class Pieces {
	/** How many texels an engraving of the room has for each block. */
	static final double TEXELS = 16;

	/**
	 * What moves as one.
	 *
	 * @param middle what it turns about
	 * @param what one of the numbers in {@link Shell}
	 * @param way four numbers. For what comes loose: where to, and when. For a stone over a pillar: how far it turns, how fast it
	 *     goes on turning, how high it floats, and when. For a far cube: how far it leans, and towards where, how fast it turns, and
	 *     how far it has turned already. For an hour: which one it is
	 */
	record Piece(Vec3 middle, int what, double... way) {
		static Piece of(AABB box, int what, double... way) {
			return new Piece(box.getCenter(), what, way);
		}
	}

	/** What is engraved at a place: x and y on the room's sheet, and which light draws it, one of the numbers in {@link Shell}. */
	@FunctionalInterface
	interface Skin {
		/** Glass without an engraving. */
		Skin PLAIN = _ -> new double[3];

		double[] at(Vec3 p);
	}

	/** Where a place is on its pane, in texels: how far along the two edges, and how long they are. The seams run along them. */
	@FunctionalInterface
	interface Edges {
		Edges OWN = (p, pane) -> {
			double a = pane.a().length() * TEXELS;
			double b = pane.b().length() * TEXELS;
			return new double[] {pane.alongA(p) * a, pane.alongB(p) * b, a, b};
		};
		/** So far from every edge that there is no seam. */
		Edges NONE = (_, _) -> new double[] {99, 99, 999, 999};

		double[] at(Vec3 p, Pane pane);
	}

	private final Batch to;

	Pieces(Batch to) {
		this.to = to;
	}

	/** A place on an engraving, counted in texels from its lower left corner. */
	static double[] spot(String name, double x, double y, int light) {
		Engraving engraving = Engraving.ROOM.get(name);
		return new double[] {engraving.x() + x, engraving.y() + y, light};
	}

	/** An engraving that fills this pane. */
	static Skin filling(Pane pane, String name, int light) {
		Engraving engraving = Engraving.ROOM.get(name);
		return p -> spot(name, pane.alongA(p) * engraving.wide(), (1 - pane.alongB(p)) * engraving.high(), light);
	}

	void pane(Pane pane, Piece piece, Skin skin, Edges edges) {
		if (!to.room()) {
			return;
		}
		Vec3 next = pane.corner().add(pane.a());
		for (Vec3 p : List.of(pane.corner(), next, next.add(pane.b()), pane.corner().add(pane.b()))) {
			put(p);
			put(pane.n());
			put(skin.at(p));
			put(edges.at(p, pane));
			put(piece.middle);
			to.put(piece.what);
			put(piece.way);
		}
	}

	private void put(Vec3 v) {
		to.put(v.x).put(v.y).put(v.z);
	}

	private void put(double[] numbers) {
		for (double number : numbers) {
			to.put(number);
		}
	}
}
