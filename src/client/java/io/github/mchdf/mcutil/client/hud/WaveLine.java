package io.github.mchdf.mcutil.client.hud;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;
import org.jspecify.annotations.Nullable;

/**
 * The one small line above the vessel that tells how far the waves of a room have come. It stays dim, lights up in
 * gold when a wave begins, hops where the number of mobs changes and fades once the room is won.
 */
public final class WaveLine {
	/** Its canvas in GUI pixels, and the height of the middle of the letters on it. */
	public static final int WIDTH = 180;
	public static final int HEIGHT = 12;
	private static final double MIDDLE = 6.333;
	private static final int LETTERS = 9;

	private static final double DIM = .72;
	private static final int GOLD = 0xFFFFE08A;
	private static final double BRIGHT = .99;
	private static final double BRIGHT_END = 1.8;
	private static final double HOP = .21;
	private static final double HOP_END = .35;
	private static final double FADE = .7;

	private Wire.@Nullable Wave wave;
	private boolean won;
	private double waveAt;
	private double leftAt;
	private double wonAt;

	/** One moment of the line; equal ones need no new painting. {@code hop} is how many of its four steps the number is still up. */
	public record Frame(String text, String number, int color, int numberColor, int hop) {
	}

	public void take(Wire.Wave next, double now) {
		if (next.phase() == null) {
			won = !won && wave != null && wave.phase().equals("ACTIVE");
			wonAt = now;
			wave = won ? wave : null;
			return;
		}
		if (wave == null || won || next.wave() != wave.wave()) {
			waveAt = now;
		}
		if (wave == null || won || !next.phase().equals(wave.phase()) || next.left() != wave.left()) {
			leftAt = now;
		}
		won = false;
		wave = next;
	}

	public void clear() {
		wave = null;
		won = false;
	}

	/** How strongly the line shows, 0 for not at all. */
	public double alpha(double now) {
		if (wave == null) {
			return 0;
		}
		return won ? DIM * Math.max(0, 1 - (now - wonAt) / FADE) : 1 - (1 - DIM) * calmed(now);
	}

	/** From 0, a wave has just begun, to 1, the line is as dim as usual. */
	private double calmed(double now) {
		if (wave.phase().equals("GAP")) {
			return 1;
		}
		double t = Math.clamp((now - waveAt - BRIGHT) / (BRIGHT_END - BRIGHT), 0, 1);
		return 1 - Math.pow(1 - t, 1.67);
	}

	public Frame frame(double now) {
		String count = "웨이브 " + wave.wave() + "/" + wave.waves();
		if (won) {
			return new Frame(count + " · 남은 적 0", "", Colors.BONE, Colors.BONE, 0);
		}
		int color = Colors.mix(GOLD, Colors.BONE, calmed(now));
		return switch (wave.phase()) {
			case "WARNING" -> new Frame(count + " · 몹이 나타나요", "", color, color, 0);
			case "GAP" -> new Frame("다음 웨이브 준비 중", "", color, color, 0);
			default -> {
				double t = now - leftAt;
				int hop = t < HOP ? 4 - (int) (t / HOP * 4) : 0;
				double settled = t < HOP ? 0 : t < HOP_END ? (int) ((t - HOP) / (HOP_END - HOP) * 4) / 4.0 : 1;
				yield new Frame(count + " · 남은 적 ", Integer.toString(wave.left()), color, Colors.mix(0xFFFFFFFF, color, settled), hop);
			}
		};
	}

	/** Paints the line on a canvas {@code scale} times as large as its size in GUI pixels. */
	public static void paint(Pixels on, Frame frame, int scale) {
		Print print = new Print(on, scale);
		int dot = print.dot();
		int base = print.base(MIDDLE, dot, LETTERS);
		int x = (WIDTH * scale - PixelFont.SMALL.width(frame.text + frame.number) * dot) / 2;
		int end = edged(on, frame.text, x, base, dot, frame.color);
		edged(on, frame.number, end, base - Math.round(frame.hop * scale / 3f), dot, frame.numberColor);
	}

	private static int edged(Pixels on, String text, int x, int base, int dot, int color) {
		for (int dx = -dot; dx <= dot; dx += dot) {
			for (int dy = -dot; dy <= dot; dy += dot) {
				on.text(PixelFont.SMALL, text, x + dx, base + dy, dot, Colors.INK);
			}
		}
		return on.text(PixelFont.SMALL, text, x, base, dot, color);
	}
}
