package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import net.minecraft.world.phys.Vec3;

/**
 * A band of glass that can bend: lines across it, one behind the other, between which it is flat. It is laid out in her own
 * space and then brought to where it is in the room.
 */
final class Strip {
	/** The middle of each line, the direction to its right end, and where the glass faces there. */
	final Vec3[] p;
	final Vec3[] side;
	final Vec3[] n;
	/** Half as long each line is, and how far along the engraving it lies, 0 to 1. */
	final double[] half;
	final double[] along;

	Strip(int lines) {
		p = new Vec3[lines];
		side = new Vec3[lines];
		n = new Vec3[lines];
		half = new double[lines];
		along = new double[lines];
	}

	void line(int i, Vec3 p, Vec3 side, double half, double along) {
		this.p[i] = p;
		this.side[i] = side;
		this.half[i] = half;
		this.along[i] = along;
	}

	/** The way it runs at a line: from the one before to the one after. */
	Vec3 way(int i) {
		return p[Math.min(p.length - 1, i + 1)].subtract(p[Math.max(0, i - 1)]);
	}

	/** Lets it face whoever has the right ends of its lines to their right, with the band running up before them, or {@code down}. */
	void face(boolean down) {
		for (int i = 0; i < p.length; i++) {
			n[i] = unit(down ? way(i).cross(side[i]) : side[i].cross(way(i)));
		}
	}

	/** Brings it out of her own space into the room. */
	void into(Fight fight) {
		for (int i = 0; i < p.length; i++) {
			p[i] = fight.world(p[i]);
			side[i] = fight.way(side[i]);
			n[i] = fight.way(n[i]);
		}
	}

	/** Turns it about an axis of length 1 through {@code middle}, which comes to {@code to}, and makes it {@code size} times as large. */
	void carry(Vec3 middle, Vec3 to, Vec3 axis, double angle, double size) {
		double sin = Math.sin(angle);
		double cos = Math.cos(angle);
		for (int i = 0; i < p.length; i++) {
			p[i] = add(to, turned(p[i].subtract(middle), axis, sin, cos), size);
			side[i] = turned(side[i], axis, sin, cos);
			n[i] = turned(n[i], axis, sin, cos);
			half[i] *= size;
		}
	}

	/** Turns a direction about an axis of length 1 by the angle that has this sine and cosine. */
	static Vec3 turned(Vec3 v, Vec3 axis, double sin, double cos) {
		return add(add(v.scale(cos), axis.cross(v), sin), axis, axis.dot(v) * (1 - cos));
	}
}
