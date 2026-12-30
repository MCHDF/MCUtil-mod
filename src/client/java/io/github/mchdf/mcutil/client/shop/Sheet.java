package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import java.util.function.Consumer;

/**
 * A piece of the window with writing on it. Its shapes are drawn one pixel for each of the window's and enlarged, the
 * writing goes on top in the finer pixels of the screen. All places are those of the window.
 */
final class Sheet {
	/** From the middle of a line of text down to where its letters stand, in pixels of the letters. */
	private static final int STAND = 5;

	private final Frame frame;
	private final int left;
	private final int top;
	private final Pixels shapes;
	private final Picture picture;

	Sheet(Frame frame, int left, int top, int width, int height) {
		this.frame = frame;
		this.left = left;
		this.top = top;
		shapes = new Pixels(width, height);
		picture = new Picture(Math.max(1, frame.size(width)), Math.max(1, frame.size(height)));
	}

	/** Begins anew with these shapes. */
	void paint(Consumer<Pixels> painter) {
		shapes.clear();
		shapes.translate(-left, -top);
		painter.accept(shapes);
		int[] out = picture.redraw().argb;
		int width = picture.pixels.width;
		for (int y = 0; y < picture.pixels.height; y++) {
			int row = Math.min(shapes.height - 1, (int) ((y + .5) / frame.scale())) * shapes.width;
			for (int x = 0; x < width; x++) {
				out[y * width + x] = shapes.argb[row + Math.min(shapes.width - 1, (int) ((x + .5) / frame.scale()))];
			}
		}
	}

	/** How wide the text is, in the window's pixels. */
	double width(PixelFont font, String text) {
		return font.width(text) * frame.letter() / frame.scale();
	}

	/** Writes one line that is {@code line} high with its top at {@code y}. Returns where it ends. */
	double print(PixelFont font, String text, double x, double y, double line, int color) {
		return print(font, text, x, y, line, frame.letter(), color);
	}

	private double print(PixelFont font, String text, double x, double y, double line, int letter, int color) {
		int stand = (int) Math.round((y - top + line / 2) * frame.scale()) + STAND * letter;
		return left + picture.pixels.text(font, text, (int) Math.round((x - left) * frame.scale()), stand, letter, color) / frame.scale();
	}

	/** Writes around the middle {@code x}. */
	void center(PixelFont font, String text, double x, double y, double line, int color) {
		print(font, text, x - width(font, text) / 2, y, line, color);
	}

	/** Writes up to {@code x}. Returns where the text begins. */
	double right(PixelFont font, String text, double x, double y, double line, int color) {
		double from = x - width(font, text);
		print(font, text, from, y, line, color);
		return from;
	}

	/** Large letters around the middle {@code x}: each of their pixels is one of the window's. */
	void title(PixelFont font, String text, double x, double y, double line, int color) {
		int letter = Math.max(1, (int) frame.scale());
		print(font, text, x - font.width(text) * letter / frame.scale() / 2, y, line, letter, color);
	}

	/** Strikes out what stands between {@code x} and {@code end}. */
	void strike(double x, double end, double y, int color) {
		int from = (int) Math.round((x - left) * frame.scale());
		picture.pixels.fill(from, (int) Math.round((y - top) * frame.scale()), (int) Math.round((end - left) * frame.scale()) - from, frame.letter(), color);
	}

	/**
	 * Writes a paragraph that breaks between words, with {@code head} in front in its own colour. Lines beyond
	 * {@code bottom} are left out. Returns the top of the line after it.
	 */
	double paragraph(PixelFont font, String head, int headColor, String text, double x, double y, double width, double line, double bottom, int color) {
		double pen = x;
		double space = width(font, " ");
		String[] first = head.isEmpty() ? new String[0] : head.split(" ");
		String[] words = text.split(" ");
		for (int i = 0; i < first.length + words.length; i++) {
			boolean inHead = i < first.length;
			String word = inHead ? first[i] : words[i - first.length];
			if (pen > x && pen + width(font, word) > x + width) {
				pen = x;
				y += line;
			}
			if (y + line > bottom) {
				return y;
			}
			pen = print(font, word, pen, y, line, inHead ? headColor : color) + (i == first.length - 1 ? 2 * space : space);
		}
		return y + line;
	}

	void draw(Stage stage) {
		draw(stage, 0, 0, 1);
	}

	/** Shows it moved by whole pixels of the window and faded. */
	void draw(Stage stage, double dx, double dy, double alpha) {
		stage.picture(picture, frame.x(left + Math.round(dx)), frame.y(top + Math.round(dy)), picture.pixels.width, picture.pixels.height, alpha, 1);
	}

	/** Shows it with its corner at {@code x y}, at another size around its middle. */
	void drawAt(Stage stage, double x, double y, double size) {
		stage.picture(picture, frame.x(x + shapes.width * (1 - size) / 2), frame.y(y + shapes.height * (1 - size) / 2),
				(int) Math.round(picture.pixels.width * size), (int) Math.round(picture.pixels.height * size), 1, 1);
	}

	/** Shows it at another size around a point of the window that stays where it is. */
	void drawSized(Stage stage, double size, double aroundX, double aroundY) {
		stage.picture(picture, frame.x(aroundX + (left - aroundX) * size), frame.y(aroundY + (top - aroundY) * size),
				(int) Math.round(picture.pixels.width * size), (int) Math.round(picture.pixels.height * size), 1, 1);
	}
}
