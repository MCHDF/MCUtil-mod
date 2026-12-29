package io.github.mchdf.mcutil.client.shop;

/**
 * Where a model stands and how it is turned: three rows of x, y, z and a shift. Every step applies to what is drawn
 * with the pose afterwards, so the outermost one comes first. X goes right, y down and z towards the viewer.
 */
final class Pose {
	double xx = 1;
	double xy;
	double xz;
	double x;
	double yx;
	double yy = 1;
	double yz;
	double y;
	double zx;
	double zy;
	double zz = 1;
	double z;

	Pose set(Pose other) {
		xx = other.xx;
		xy = other.xy;
		xz = other.xz;
		x = other.x;
		yx = other.yx;
		yy = other.yy;
		yz = other.yz;
		y = other.y;
		zx = other.zx;
		zy = other.zy;
		zz = other.zz;
		z = other.z;
		return this;
	}

	/** Starts anew at this point. */
	Pose at(double x, double y, double z) {
		xx = yy = zz = 1;
		xy = xz = yx = yz = zx = zy = 0;
		this.x = x;
		this.y = y;
		this.z = z;
		return this;
	}

	Pose move(double dx, double dy, double dz) {
		x += xx * dx + xy * dy + xz * dz;
		y += yx * dx + yy * dy + yz * dz;
		z += zx * dx + zy * dy + zz * dz;
		return this;
	}

	Pose size(double sx, double sy, double sz) {
		xx *= sx;
		yx *= sx;
		zx *= sx;
		xy *= sy;
		yy *= sy;
		zy *= sy;
		xz *= sz;
		yz *= sz;
		zz *= sz;
		return this;
	}

	Pose size(double s) {
		return size(s, s, s);
	}

	Pose turnX(double angle) {
		double c = Math.cos(angle);
		double s = Math.sin(angle);
		double a = xy;
		xy = a * c + xz * s;
		xz = xz * c - a * s;
		a = yy;
		yy = a * c + yz * s;
		yz = yz * c - a * s;
		a = zy;
		zy = a * c + zz * s;
		zz = zz * c - a * s;
		return this;
	}

	Pose turnY(double angle) {
		double c = Math.cos(angle);
		double s = Math.sin(angle);
		double a = xx;
		xx = a * c - xz * s;
		xz = a * s + xz * c;
		a = yx;
		yx = a * c - yz * s;
		yz = a * s + yz * c;
		a = zx;
		zx = a * c - zz * s;
		zz = a * s + zz * c;
		return this;
	}

	Pose turnZ(double angle) {
		double c = Math.cos(angle);
		double s = Math.sin(angle);
		double a = xx;
		xx = a * c + xy * s;
		xy = xy * c - a * s;
		a = yx;
		yx = a * c + yy * s;
		yy = yy * c - a * s;
		a = zx;
		zx = a * c + zy * s;
		zy = zy * c - a * s;
		return this;
	}
}
