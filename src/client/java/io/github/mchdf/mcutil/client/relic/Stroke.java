package io.github.mchdf.mcutil.client.relic;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What the brush has painted on the view: points from its middle to the right and upwards, the view being 1 high.
 * The numbers that tell the shapes apart are the design's.
 */
final class Stroke {
	/** The shapes in the order the plugin counts them. */
	enum Shape {
		RING("묶기"), CUT("베기"), BOLT("핏빛 번개");

		final String label;

		Shape(String label) {
			this.label = label;
		}
	}

	record Point(double x, double y) {
		double to(Point other) {
			return Math.hypot(other.x - x, other.y - y);
		}
	}

	/** The mouse has to move this far for another point, and the whole stroke this far to be one. */
	private static final double STEP = .006;
	private static final double SHORTEST = .08;
	/** The plugin takes 6 to 40 points. */
	private static final int SENT = 40;

	private final List<Point> points = new ArrayList<>();
	private double length;

	void to(double x, double y) {
		Point next = new Point(x, y);
		double way = points.isEmpty() ? 0 : points.getLast().to(next);
		if (points.isEmpty() || way > STEP) {
			points.add(next);
			length += way;
		}
	}

	List<Point> points() {
		return points;
	}

	/** What was meant, or null if this is only a dab. */
	@Nullable Shape shape() {
		if (length < SHORTEST) {
			return null;
		}
		int[] corners = corners();
		int all = corners[0] + corners[1];
		boolean closed = points.getFirst().to(points.getLast()) < length * .24;
		// Painted fast, or with few pictures a second, a ring has corners too, but all of them turn the same way.
		if (closed && (all < 3 || corners[0] == 0 || corners[1] == 0)) {
			return Shape.RING;
		}
		return all >= 2 ? Shape.BOLT : Shape.CUT;
	}

	/** How often it turns sharply to the right and to the left, looked at in fourteen steps. */
	private int[] corners() {
		List<Point> rough = new ArrayList<>(List.of(points.getFirst()));
		for (Point point : points) {
			if (rough.getLast().to(point) > length / 14) {
				rough.add(point);
			}
		}
		int[] corners = new int[2];
		double before = Double.NaN;
		for (int i = 1; i < rough.size(); i++) {
			double way = Math.atan2(rough.get(i).y - rough.get(i - 1).y, rough.get(i).x - rough.get(i - 1).x);
			double turn = Math.IEEEremainder(way - before, 2 * Math.PI);
			if (Math.abs(turn) > 1.1) {
				corners[turn < 0 ? 0 : 1]++;
			}
			before = way;
		}
		return corners;
	}

	/** The same stroke in points evenly apart, few enough to be sent. */
	List<Point> even() {
		List<Point> even = new ArrayList<>(SENT);
		double gone = 0;
		int at = 1;
		for (int i = 0; i < SENT; i++) {
			double want = length * i / (SENT - 1);
			while (at < points.size() - 1 && gone + points.get(at - 1).to(points.get(at)) < want) {
				gone += points.get(at - 1).to(points.get(at));
				at++;
			}
			Point from = points.get(at - 1);
			Point to = points.get(at);
			double k = Math.clamp((want - gone) / from.to(to), 0, 1);
			even.add(new Point(from.x + (to.x - from.x) * k, from.y + (to.y - from.y) * k));
		}
		return even;
	}
}
