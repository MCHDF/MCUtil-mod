package io.github.mchdf.mcutil.client.shop;

/** Where the window appears: the game's screen, or a PNG while developing. Everything is in the screen's own pixels. */
public interface Stage {
	/** Lays the picture over what is there, stretched to this size, faded to {@code alpha} and darkened to {@code light}. */
	void picture(Picture picture, int x, int y, int width, int height, double alpha, double light);

	/** Adds the picture as light: bright places take little more of it. */
	void glow(Picture picture, int x, int y, int width, int height, double strength);

	void fill(int x, int y, int width, int height, int argb);
}
