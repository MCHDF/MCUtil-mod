package io.github.mchdf.mcutil.client.gear;

/** A rectangle of the window, in units. */
record Area(int x, int y, int w, int h) {
	boolean has(double px, double py) {
		return px >= x && py >= y && px < x + w && py < y + h;
	}
}
