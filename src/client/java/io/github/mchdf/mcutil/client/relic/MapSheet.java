package io.github.mchdf.mcutil.client.relic;

import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.map.Chart;
import io.github.mchdf.mcutil.client.map.MapIcons;
import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;
import java.util.IntSummaryStatistics;
import org.jspecify.annotations.Nullable;

/**
 * The parchment of {@link TornMap} with the rooms of the floor. Places are counted like the design's: from the middle of
 * the view to the right and upwards, the view being 1 high; {@code unit} is how many pixels that is, {@code dot} how
 * many make a GUI pixel. All of it goes onto a canvas {@link #WIDTH} by {@link #HEIGHT} around the sheet's middle.
 */
final class MapSheet {
	/** The sheet, how far above the middle of the view it is, and with its shine around it. */
	private static final double WIDE = .76;
	private static final double TALL = .60;
	static final double UP = .085;
	static final double WIDTH = WIDE + .16;
	static final double HEIGHT = TALL + .16;
	/** Where the line of text stands. */
	private static final double TEXT = UP - .245;

	/** From one room to the next, half a room's size, and the space for them all. */
	private static final double PITCH_X = .128;
	private static final double PITCH_Y = .152;
	private static final double ROOM_X = .043;
	private static final double ROOM_Y = .052;
	private static final double SPACE_X = .70;
	private static final double SPACE_Y = .48;
	/** The middle of the rooms, from the middle of the view. */
	private static final double ROOMS_UP = .095;

	private static final int[] PAPER = {0xFFEAD5A6, 0xFFD3B27C, 0xFF93683A};
	private static final int SHINE = 0xFFA060FF;
	private static final int STAIN = 0xFF5A3418;
	private static final int ROAD = 0xFF5B3A24;
	private static final int LINE = 0xFF4A2B17;
	private static final int ROOM = 0xFFC49A62;
	private static final int HERE = 0xFFF6ECD2;
	private static final int MYSELF = 0xFFB3202E;
	private static final int PICKED = 0xFF7A3FD0;
	private static final int PICKED_LINE = 0xFFE9D0FF;
	private static final int PICKED_ICON = 0xFFF6ECFF;
	private static final String FIGURE = "...XXX... ..XXXXX.. ..XXXXX.. ...XXX... ..XXXXX.. .XXXXXXX. .XXXXXXX. ......... .........";

	private final Chart chart;
	/** The middle of the known rooms on the floor's grid. */
	private final double gridX;
	private final double gridZ;
	/** How much smaller than the design's five by three the rooms have to be. */
	private final double shrunk;

	MapSheet(Wire.Floor floor) {
		chart = new Chart(floor);
		IntSummaryStatistics columns = floor.rooms().stream().mapToInt(Wire.Room::x).summaryStatistics();
		IntSummaryStatistics rows = floor.rooms().stream().mapToInt(Wire.Room::z).summaryStatistics();
		gridX = (columns.getMin() + columns.getMax()) / 2.0;
		gridZ = (rows.getMin() + rows.getMax()) / 2.0;
		shrunk = Math.min(1, Math.min(SPACE_X / ((columns.getMax() - columns.getMin() + 1) * PITCH_X),
				SPACE_Y / ((rows.getMax() - rows.getMin() + 1) * PITCH_Y)));
	}

	// ---- where the rooms are ----

	private double x(Wire.Room room) {
		return (room.x() - gridX) * PITCH_X * shrunk;
	}

	private double y(Wire.Room room) {
		return ROOMS_UP - (room.z() - gridZ) * PITCH_Y * shrunk;
	}

	/** The room to be picked at this place, or null: only one somebody has been in, and not the one the player is in. */
	Wire.@Nullable Room at(double x, double y) {
		for (Wire.Room room : chart.floor.rooms()) {
			if (room.visited() && !chart.here(room) && Math.abs(x - x(room)) < .05 * shrunk && Math.abs(y - y(room)) < .056 * shrunk) {
				return room;
			}
		}
		return null;
	}

	// ---- the paper ----

	static void paintPaper(Pixels on, double unit, int dot) {
		double middleX = on.width / 2.0;
		double middleY = on.height / 2.0;
		double halfWide = WIDE / 2 * unit;
		double halfTall = TALL / 2 * unit;
		double glow = 8 * dot;
		int[] shades = shades();
		double reach = .46 * unit;
		double[] tops = new double[on.width];
		double[] bottoms = new double[on.width];
		for (int px = 0; px < on.width; px++) {
			double along = (px + .5 - middleX + halfWide) / WIDE / unit * 26;
			tops[px] = -halfTall + rag(along, 0, unit);
			bottoms[px] = halfTall + rag(along, 80, unit);
		}
		for (int py = 0; py < on.height; py++) {
			double y = py + .5 - middleY;
			double down = (y + halfTall) / TALL / unit * 22;
			double left = -halfWide + rag(down, 120, unit);
			double right = halfWide + rag(down, 40, unit);
			for (int px = 0; px < on.width; px++) {
				double x = px + .5 - middleX;
				double outX = Math.max(left - x, x - right);
				double outY = Math.max(tops[px] - y, y - bottoms[px]);
				double out = outX > 0 && outY > 0 ? Math.hypot(outX, outY) : Math.max(outX, outY);
				if (out > -1 && out < 3 * glow) {
					double fall = Math.max(0, out) / glow;
					on.dot(px, py, Colors.alpha(SHINE, .5 * Math.exp(-fall * (1.1 + fall * .5))));
				}
				if (out < .5) {
					int color = shades[(int) Math.min(shades.length - 1, Math.sqrt(x * x + y * y) / reach * (shades.length - 1))];
					on.dot(px, py, out > -.5 ? Colors.alpha(color, .5 - out) : color);
				}
			}
		}
		for (int i = 0; i < 90; i++) {
			double wide = Maths.hash(i + 200) * 9 + 1;
			double x = (Maths.hash(i + 300) * .72 - .36) * unit;
			double y = -(Maths.hash(i + 400) * .56 - .28) * unit;
			on.fill((int) (middleX + x), (int) (middleY + y), (int) Math.ceil(Math.min(wide * dot, .37 * unit - x)), (int) Math.ceil(wide * .4 * dot),
					Colors.alpha(STAIN, .04 + Maths.hash(i) * .08));
		}
	}

	/** The torn edge at a place counted in its corners, each a little in or out. */
	private static double rag(double at, int seed, double unit) {
		double from = Math.floor(at);
		return (Maths.lerp(Maths.hash(from + seed), Maths.hash(from + 1 + seed), at - from) - .5) * .022 * unit;
	}

	/** The paper's colours from its middle to its edge. */
	private static int[] shades() {
		int[] shades = new int[256];
		for (int i = 0; i < shades.length; i++) {
			double r = i / (shades.length - 1.0);
			shades[i] = r < .7 ? Colors.mix(PAPER[0], PAPER[1], r / .7) : Colors.mix(PAPER[1], PAPER[2], (r - .7) / .3);
		}
		return shades;
	}

	// ---- the rooms ----

	void paintRooms(Pixels on, double unit, int dot, Wire.@Nullable Room picked) {
		double middleX = on.width / 2.0;
		double middleY = on.height / 2.0 + UP * unit;
		int thick = Math.max(1, (int) Math.round(3 * dot * shrunk));
		for (Chart.Link link : chart.links) {
			double x = middleX + x(link.from()) * unit;
			double y = middleY - y(link.from()) * unit;
			int length = (int) Math.round((link.east() ? PITCH_X : PITCH_Y) * shrunk * unit);
			on.alpha = link.from().visited() && link.to().visited() ? 1 : .5;
			for (int gone = 0; gone < length; gone += 8 * dot) {
				int dash = Math.min(7 * dot, length - gone);
				if (link.east()) {
					on.fill((int) Math.round(x) + gone, (int) Math.round(y - thick / 2.0), dash, thick, ROAD);
				} else {
					on.fill((int) Math.round(x - thick / 2.0), (int) Math.round(y) + gone, thick, dash, ROAD);
				}
			}
		}
		on.alpha = 1;
		for (Wire.Room room : chart.floor.rooms()) {
			paintRoom(on, room, room == picked, middleX + x(room) * unit, middleY - y(room) * unit, unit, dot);
		}
	}

	private void paintRoom(Pixels on, Wire.Room room, boolean picked, double x, double y, double unit, int dot) {
		int left = (int) Math.round(x - ROOM_X * shrunk * unit);
		int top = (int) Math.round(y - ROOM_Y * shrunk * unit);
		int wide = (int) Math.round(ROOM_X * 2 * shrunk * unit);
		int tall = (int) Math.round(ROOM_Y * 2 * shrunk * unit);
		if (picked) {
			shine(on, left, top, wide, tall, 6 * dot);
		}
		boolean here = chart.here(room);
		// Nobody has been in this one: it is only sketched.
		on.alpha = room.visited() || here ? 1 : .4;
		on.erase(left, top, wide, tall);
		if (room.visited() || here) {
			on.fill(left, top, wide, tall, picked ? PICKED : here ? HERE : ROOM);
		}
		for (int i = 0; i < 2 * dot; i++) {
			on.frame(left - dot + i, top - dot + i, wide + 2 * dot - 2 * i, tall + 2 * dot - 2 * i, picked ? PICKED_LINE : LINE);
		}
		String icon = here ? FIGURE : room.type() == null ? null : MapIcons.of(room.type());
		if (icon != null) {
			int size = Math.max(1, Math.min(dot, (wide - 2 * dot) / 9));
			int row = 0;
			for (String line : icon.split(" ")) {
				for (int i = 0; i < line.length(); i++) {
					if (line.charAt(i) == 'X') {
						on.fill((int) Math.round(x - 4.5 * size) + i * size, (int) Math.round(y - 4.5 * size) + row * size, size, size,
								here ? MYSELF : picked ? PICKED_ICON : LINE);
					}
				}
				row++;
			}
		}
		on.alpha = 1;
	}

	private static void shine(Pixels on, int left, int top, int wide, int tall, double soft) {
		int reach = (int) Math.ceil(soft * 2.5);
		for (int y = -reach; y < tall + reach; y++) {
			for (int x = -reach; x < wide + reach; x++) {
				double out = Math.hypot(Math.max(0, Math.max(-x, x - wide)), Math.max(0, Math.max(-y, y - tall))) / soft;
				on.dot(left + x, top + y, Colors.alpha(0xFFA040FF, .5 * Math.exp(-out * (1.1 + out * .5))));
			}
		}
	}

	// ---- the line below ----

	/** What the text says, around the middle of a canvas of its own. */
	static void paintWords(Pixels on, int dot, Wire.@Nullable Room picked) {
		String text = words(picked);
		int left = on.width / 2 - PixelFont.NORMAL.width(text) * dot / 2;
		int line = on.height / 2 + 4 * dot;
		on.text(PixelFont.NORMAL, text, left + dot, line + dot, dot, Colors.INK);
		on.text(PixelFont.NORMAL, text, left, line, dot, Colors.TEXT);
	}

	/** How far the middle of the text is below the sheet's. */
	static double wordsDown() {
		return UP - TEXT;
	}

	private static String words(Wire.@Nullable Room picked) {
		if (picked == null) {
			return "갈 방을 골라요";
		}
		return switch (picked.type()) {
			case "SHOP" -> "상점으로";
			case "TREASURE" -> "보물 방으로";
			case "START" -> "시작 방으로";
			case "SECRET" -> "비밀 방으로";
			case "BOSS" -> "보스 방으로";
			case null, default -> "전투 방으로";
		};
	}
}
