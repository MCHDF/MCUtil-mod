package io.github.mchdf.mcutil.client.pixel;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.zip.GZIPInputStream;
import org.jspecify.annotations.Nullable;

/**
 * The Galmuri pixel fonts (© Lee Minseo, SIL Open Font License, see {@code assets/mcutil/font/license.txt}), as
 * bitmaps that {@code tools/font.py} takes from the font's own BDF files. Every pixel of a letter is one GUI pixel.
 */
public final class PixelFont {
	/** The ordinary letters, 12 pixels to a line. */
	public static final PixelFont NORMAL = new PixelFont("galmuri11", null);
	/** The same in bold, for headings and numbers that matter. Signs it lacks, such as −, are those of {@link #NORMAL}. */
	public static final PixelFont BOLD = new PixelFont("galmuri11-bold", NORMAL);
	/** Smaller letters, 10 pixels to a line. */
	public static final PixelFont SMALL = new PixelFont("galmuri9", null);

	private record Glyph(int advance, int left, int top, int width, int[] rows) {
	}

	private final String name;
	private final @Nullable PixelFont spare;
	private volatile Glyph[] glyphs;

	private PixelFont(String name, @Nullable PixelFont spare) {
		this.name = name;
		this.spare = spare;
	}

	private Glyph glyph(char letter) {
		if (glyphs == null) {
			glyphs = read();
		}
		Glyph glyph = glyphs[letter];
		return glyph != null ? glyph : spare != null ? spare.glyph(letter) : glyphs['?'];
	}

	private Glyph[] read() {
		Glyph[] out = new Glyph[Character.MAX_VALUE + 1];
		out['?'] = new Glyph(6, 0, 0, 0, new int[0]);
		try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Images.stream("mcutil:font/" + name + ".glyphs"))))) {
			for (int count = in.readInt(); count > 0; count--) {
				char letter = in.readChar();
				int advance = in.readByte();
				int left = in.readByte();
				int top = in.readByte();
				int width = in.readByte();
				int[] rows = new int[in.readByte()];
				for (int i = 0; i < rows.length; i++) {
					rows[i] = in.readUnsignedShort();
				}
				out[letter] = new Glyph(advance, left, top, width, rows);
			}
		} catch (IOException e) {
			System.getLogger("mcutil").log(System.Logger.Level.WARNING, "No font " + name, e);
		}
		return out;
	}

	/** How far the text moves the pen, the gap after the last letter included. */
	public int width(String text) {
		int width = 0;
		for (int i = 0; i < text.length(); i++) {
			width += glyph(text.charAt(i)).advance;
		}
		return width;
	}

	int draw(Pixels on, String text, int x, int y, int scale, int color) {
		for (int i = 0; i < text.length(); i++) {
			Glyph glyph = glyph(text.charAt(i));
			for (int row = 0; row < glyph.rows.length; row++) {
				int bits = glyph.rows[row];
				for (int column = 0; column < glyph.width; column++) {
					if ((bits & 0x8000 >> column) != 0) {
						on.fill(x + (glyph.left + column) * scale, y + (row - glyph.top) * scale, scale, scale, color);
					}
				}
			}
			x += glyph.advance * scale;
		}
		return x;
	}
}
