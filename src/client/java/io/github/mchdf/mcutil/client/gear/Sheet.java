package io.github.mchdf.mcutil.client.gear;

import io.github.mchdf.mcutil.client.pixel.Image;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import java.util.ArrayList;
import java.util.List;

/**
 * The canvas for letters, laid over the one for shapes. Its pixels are finer than the window's units: {@code per} of
 * them make one. Places and widths are given in units, a line of text by its upper edge and {@link #LINE} high.
 */
record Sheet(Pixels on, double per) {
	/** Height of a line of text, in units. */
	static final int LINE = 10;
	/** From the middle of a line down to where its letters stand, in the letters' own pixels. */
	private static final int STAND = 5;

	private int at(double units) {
		return nearest(units * per);
	}

	/** Halves go down, as in the design. */
	private static int nearest(double pixels) {
		return (int) Math.ceil(pixels - .5);
	}

	private int foot(double top, int scale) {
		return at(top + LINE * scale / 2.0) + STAND * scale;
	}

	/** How wide the text is, in units. */
	double width(PixelFont font, String text) {
		return font.width(text) / per;
	}

	void text(PixelFont font, String text, double x, double top, int color) {
		on.text(font, text, at(x), foot(top, 1), color);
	}

	void right(PixelFont font, String text, double x, double top, int color) {
		on.right(font, text, at(x), foot(top, 1), color);
	}

	void centered(PixelFont font, String text, double x, double top, int color) {
		centered(font, text, x, top, 1, color);
	}

	/** Text around {@code x}, enlarged {@code scale} times, on a line enlarged as much. */
	void centered(PixelFont font, String text, double x, double top, int scale, int color) {
		on.text(font, text, nearest(x * per - font.width(text) * scale / 2.0), foot(top, scale), scale, color);
	}

	/** Draws a picture into a square with this side. */
	void image(Image image, double x, double y, double side) {
		on.image(image, 0, 0, image.width(), image.height(), at(x), at(y), at(side), at(side));
	}

	/** The text, or as much of it as fits into {@code width} units with an ellipsis. */
	String cut(PixelFont font, String text, double width) {
		if (width(font, text) <= width) {
			return text;
		}
		int end = text.length();
		while (end > 0 && width(font, text.substring(0, end) + "…") > width) {
			end--;
		}
		return text.substring(0, end).stripTrailing() + "…";
	}

	/** Breaks the text at blanks into lines of {@code width} units; the first one begins {@code indent} units in. */
	List<String> wrap(PixelFont font, String text, double indent, double width) {
		List<String> lines = new ArrayList<>();
		String line = "";
		double room = width - indent;
		for (String word : text.split(" ")) {
			String longer = line.isEmpty() ? word : line + ' ' + word;
			if (width(font, longer) <= room) {
				line = longer;
			} else {
				if (!line.isEmpty() || lines.isEmpty() && indent > 0) {
					lines.add(line);
					room = width;
				}
				line = word;
			}
		}
		lines.add(line);
		return lines;
	}
}
