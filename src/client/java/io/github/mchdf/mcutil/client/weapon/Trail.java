package io.github.mchdf.mcutil.client.weapon;

import io.github.mchdf.mcutil.client.fx.Maths;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * The way something thrown has come, from the hand that threw it. The game lets it begin at the eye; here the first
 * blocks lead over from the hand to where it really is.
 */
final class Trail {
	private static final double LEAD = 6;
	private final int most;
	private final double spacing;
	private final List<Vec3> points = new ArrayList<>();
	private final Vec3 aside;
	private Vec3 last;
	private double way;
	private double lost;

	/** A trail of at most so many points, that many blocks apart. */
	Trail(Vec3 hand, Vec3 first, int most, double spacing) {
		this.most = most;
		this.spacing = spacing;
		aside = hand.subtract(first);
		last = first;
		points.add(hand);
		points.add(hand);
	}

	/** Leads it on to this place. */
	void to(Vec3 place) {
		way += place.distanceTo(last);
		last = place;
		Vec3 point = Maths.add(place, aside, Math.max(0, 1 - way / LEAD));
		Vec3 before = points.get(points.size() - 2);
		for (double far = before.distanceTo(point); far >= spacing; far -= spacing) {
			before = before.lerp(point, spacing / far);
			points.set(points.size() - 1, before);
			points.add(point);
			if (points.size() > most) {
				points.removeFirst();
			}
		}
		points.set(points.size() - 1, point);
	}

	/** Lets it follow its end and disappear there, {@code n} points at a time. */
	void shorten(double n) {
		for (lost += n; lost >= 1 && points.size() > 2; lost--) {
			points.removeFirst();
		}
	}

	/** From its beginning to its end. */
	List<Vec3> points() {
		return points;
	}
}
