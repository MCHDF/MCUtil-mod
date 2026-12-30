package io.github.mchdf.mcutil.client.map;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The map of the floor: touching cells on ragged dark ground with a bright line around the whole. It stands still
 * except for four moments, each of which plays once: another room is entered, the boss room is entered, the bell
 * finds a secret room, a room is cleared. {@link #show} notices them by itself.
 */
public final class MiniMap {
	/** From one cell to the next, the wall between them and the cell inside of it. */
	private static final int PITCH = 13;
	private static final int WALL = 2;
	private static final int CELL = PITCH - WALL;
	private static final int MARGIN = 5;
	/** What stays empty at each side of the picture, outside of the bright line. */
	public static final int RIM = 2;

	private static final int GROUND = Colors.INK;
	private static final int LINE = Colors.BONE;
	private static final int HERE = Colors.TEXT;
	private static final int UNKNOWN = 0xFF4A363C;
	private static final int DONE = 0xFF8C7A75;
	private static final int FIGHT = 0xFFB51F28;
	private static final int FOUND = 0xFF24172F;
	private static final int FOUND_EDGE = 0xFFB98AF0;
	private static final int ICON_HERE = 0xFF5A1218;
	private static final int SHADE = 0x47000000;
	private static final int DOOR = 0xFF6B5956;
	private static final int DOOR_SHUT = 0xFFFF4A4F;
	private static final int PARTY = 0xFF74E4E0;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int ECHO = 0xFFC9A2FF;

	/** Milliseconds after a move until the rooms it made known show up. */
	private static final int NEW_ROOMS = 260;
	/** The bell's sound: its first radius, how far it goes each step, the steps' and the second wave's milliseconds. */
	private static final int SONAR_FROM = 7;
	private static final int SONAR_PACE = 2;
	private static final int SONAR_STEP = 40;
	private static final int SONAR_AGAIN = 240;

	private enum Kind { MOVE, FIND, CLEAR }

	/** Something that happened to the map and is being played, and the map before it. */
	private record Moment(Kind kind, Chart before, double at) {
	}

	/** A room that was not on the map before the present moment, and its piece of the ground. */
	private record NewRoom(Wire.Room room, Ground ground) {
	}

	private @Nullable Chart chart;
	private @Nullable Moment moment;
	private @Nullable Ground ground;
	private @Nullable Ground groundBefore;
	private List<NewRoom> newRooms = List.of();
	/** How long the present moment takes, in milliseconds. */
	private int length;

	/** Takes in a new state of the floor at {@code now} seconds; the first one of a floor plays nothing. */
	public void show(Wire.Floor floor, double now) {
		Chart next = new Chart(floor);
		if (chart == null || chart.floor.id() != floor.id()) {
			moment = null;
		} else {
			Kind kind = kind(chart, next);
			if (kind != null) {
				moment = new Moment(kind, chart, now);
			}
		}
		chart = next;
		ground = new Ground(floor, floor.rooms());
		groundBefore = moment == null ? ground
				: new Ground(floor, floor.rooms().stream().filter(moment.before::knows).toList());
		newRooms = floor.rooms().stream().filter(this::fresh).map(room -> new NewRoom(room, new Ground(floor, List.of(room)))).toList();
		length = length();
	}

	/** Forgets the floor; nothing is drawn until the next {@link #show}. */
	public void clear() {
		chart = null;
		moment = null;
	}

	public boolean empty() {
		return chart == null;
	}

	private static @Nullable Kind kind(Chart old, Chart next) {
		if (next.here != null && (old.here == null || !Chart.same(old.here, next.here))) {
			return Kind.MOVE;
		}
		Kind kind = null;
		for (Wire.Room room : next.floor.rooms()) {
			if (Chart.found(room) && !old.knows(room)) {
				return Kind.FIND;
			}
			if (cleared(old, room)) {
				kind = Kind.CLEAR;
			}
		}
		return kind;
	}

	private static boolean cleared(Chart old, Wire.Room room) {
		Wire.Room before = old.find(room);
		return room.cleared() && before != null && !before.cleared();
	}

	private int length() {
		if (moment == null) {
			return 0;
		}
		return switch (moment.kind) {
			case MOVE -> 700;
			case CLEAR -> 420;
			case FIND -> Math.max(SONAR_AGAIN + (reach() - SONAR_FROM) / SONAR_PACE * SONAR_STEP + 120, latest() + 760);
		};
	}

	/** Whether the picture still changes by itself and has to be painted again. */
	public boolean moving(double now) {
		return moment != null && (now - moment.at) * 1000 <= length;
	}

	public int width() {
		return width(chart.floor);
	}

	public int height() {
		return height(chart.floor);
	}

	static int width(Wire.Floor floor) {
		return floor.columns() * PITCH + WALL + MARGIN * 2;
	}

	static int height(Wire.Floor floor) {
		return floor.rows() * PITCH + WALL + MARGIN * 2 + 1;
	}

	/** Where the walls of the room's cell begin. */
	static int left(Wire.Floor floor, Wire.Room room) {
		return MARGIN + (room.x() - floor.x()) * PITCH;
	}

	static int top(Wire.Floor floor, Wire.Room room) {
		return MARGIN + (room.z() - floor.z()) * PITCH;
	}

	private int x(Wire.Room room) {
		return left(chart.floor, room) + WALL;
	}

	private int y(Wire.Room room) {
		return top(chart.floor, room) + WALL;
	}

	/** What the room the player is in is called, or null. */
	public @Nullable String place(boolean practice) {
		if (chart == null || chart.here == null || chart.here.type() == null) {
			return null;
		}
		return switch (chart.here.type()) {
			case "START" -> practice ? "연습방" : "시작 방";
			case "SHOP" -> "상점";
			case "TREASURE" -> "보물 방";
			case "SECRET" -> "비밀 방";
			case "BOSS" -> "보스 방";
			default -> "전투 방";
		};
	}

	// ---- drawing ------------------------------------------------------------------------------------------

	public void paint(Pixels on, double now) {
		double t = moment == null || !moving(now) ? length + 1 : (now - moment.at) * 1000;
		List<Wire.Room> rooms = chart.floor.rooms();
		// The line around the map jumps to its new shape at once, when the last new room has shown up.
		(t < latest() ? groundBefore : ground).drawLine(on, LINE);
		groundBefore.drawGround(on, GROUND);
		for (NewRoom found : newRooms) {
			if (t >= appears(found.room)) {
				found.ground.drawGround(on, GROUND);
			}
		}
		for (Wire.Room room : rooms) {
			cell(on, room, t);
		}
		if (moment != null) {
			switch (moment.kind) {
				case MOVE -> entered(on, t);
				case FIND -> echo(on, t);
				case CLEAR -> drain(on, t);
			}
		}
		for (Wire.Room room : rooms) {
			icon(on, room, t);
		}
		for (Chart.Link link : chart.links) {
			door(on, link, t);
		}
		if (moment != null) {
			sparkle(on, t);
		}
		for (Wire.Room room : rooms) {
			if (chart.party(room)) {
				int x = x(room) + CELL - 3;
				int y = y(room) + CELL - 3;
				on.fill(x - 1, y - 1, 5, 5, GROUND);
				on.fill(x, y, 3, 3, PARTY);
			}
		}
	}

	private void cell(Pixels on, Wire.Room room, double t) {
		int x = x(room);
		int y = y(room);
		boolean here = chart.here(room);
		boolean found = Chart.found(room);
		on.alpha = appearing(room, t);
		if (here) {
			on.cut(x - 1, y - 1, CELL + 2, CELL + 2, HERE);
		}
		on.cut(x, y, CELL, CELL, here && !Chart.fight(room) ? HERE : found ? FOUND : fill(room));
		if (found) {
			for (int k = 0; k < CELL; k += 4) {
				on.fill(x + 1 + k, y, 2, 1, FOUND_EDGE);
				on.fill(x + k, y + CELL - 1, 2, 1, FOUND_EDGE);
				on.fill(x, y + 1 + k, 1, 2, FOUND_EDGE);
				on.fill(x + CELL - 1, y + k, 1, 2, FOUND_EDGE);
			}
		} else {
			on.fill(x + 1, y + CELL - 1, CELL - 2, 1, SHADE);
		}
		on.alpha = 1;
	}

	private static int fill(Wire.Room room) {
		if (!room.visited() || room.type() == null) {
			return UNKNOWN;
		}
		return switch (room.type()) {
			case "SHOP" -> 0xFF54401A;
			case "TREASURE" -> 0xFF5E3315;
			case "SECRET" -> 0xFF40275A;
			case "BOSS" -> 0xFF6B101A;
			case "COMBAT" -> room.cleared() ? DONE : FIGHT;
			default -> DONE;
		};
	}

	private void icon(Pixels on, Wire.Room room, double t) {
		boolean found = Chart.found(room);
		if (room.type() == null || !room.visited() && !found) {
			return;
		}
		boolean fight = Chart.fight(room);
		String icon = fight && room.type().equals("COMBAT") ? MapIcons.FIGHT : MapIcons.of(room.type());
		if (icon == null) {
			return;
		}
		int color = chart.here(room) && !fight ? ICON_HERE : switch (room.type()) {
			case "START" -> 0xFF33262A;
			case "SHOP" -> 0xFFFFD15C;
			case "TREASURE" -> 0xFFFFA64D;
			case "SECRET" -> Colors.VIOLET;
			default -> Colors.TEXT;
		};
		on.alpha = appearing(room, t);
		if (fresh(room) && moment.kind == Kind.FIND) {
			// The eye opens: shut, half open, open.
			double open = t - appears(room) - 120;
			on.alpha = open < 0 ? 0 : 1;
			if (open < 290) {
				icon = open < 200 ? MapIcons.EYE_SHUT : MapIcons.EYE_HALF;
				color = Colors.TEXT;
			}
		}
		on.stamp(icon, color, x(room) + 1, y(room) + 1);
		on.alpha = 1;
	}

	private void door(Pixels on, Chart.Link link, double t) {
		int x = x(link.to()) - WALL;
		int y = y(link.to()) - WALL;
		on.alpha = Math.min(appearing(link.from(), t), appearing(link.to(), t));
		if (link.cracked()) {
			for (int i = 0; i < 3; i++) {
				on.dot(link.east() ? x + i % 2 : x + 5 + i * 2, link.east() ? y + 5 + i * 2 : y + i % 2, FOUND_EDGE);
			}
		} else {
			boolean beside = link.touches(chart.here);
			doorway(on, link, x, y, link.shut() ? DOOR_SHUT : beside ? HERE : DOOR);
			on.alpha = 1;
			if (moment != null && beside) {
				if (moment.kind == Kind.MOVE && link.touches(moment.before.here) && t < 150) {
					doorway(on, link, x, y, WHITE);
				} else if (moment.kind == Kind.CLEAR && t < 420) {
					// The doors of a cleared room stay red until it has emptied, then give one flash.
					doorway(on, link, x, y, t < 280 ? DOOR_SHUT : WHITE);
				}
			}
		}
		on.alpha = 1;
	}

	private static void doorway(Pixels on, Chart.Link link, int x, int y, int color) {
		if (link.east()) {
			on.fill(x, y + 5, WALL, 5, color);
		} else {
			on.fill(x + 5, y, 5, WALL, color);
		}
	}

	// ---- the four moments ---------------------------------------------------------------------------------

	private boolean fresh(Wire.Room room) {
		return moment != null && !moment.before.knows(room);
	}

	/** When a room that was not on the map before shows up, in milliseconds after the moment. */
	private int appears(Wire.Room room) {
		return moment.kind == Kind.FIND ? heard(room) : NEW_ROOMS;
	}

	/** When the last of the new rooms shows up, 0 without any. */
	private int latest() {
		int latest = 0;
		for (NewRoom found : newRooms) {
			latest = Math.max(latest, appears(found.room));
		}
		return latest;
	}

	/** How much of the room there is to see: all of it, except while it shows up. */
	private double appearing(Wire.Room room, double t) {
		if (!fresh(room)) {
			return 1;
		}
		double since = t - appears(room);
		return since < 60 ? 0 : since < 120 ? .5 : 1;
	}

	/** One at {@code start}, nothing {@code time} later, going down in steps. */
	private static double fading(double t, double start, double time, int steps) {
		double gone = (t - start) / time;
		return gone < 0 || gone >= 1 ? 0 : 1 - Math.floor(gone * steps) / steps;
	}

	private void entered(Pixels on, double t) {
		if (chart.here == null) {
			return;
		}
		int x = x(chart.here);
		int y = y(chart.here);
		boolean fight = Chart.fight(chart.here);
		if (fight && chart.here.type().equals("BOSS")) {
			for (int beat = 0; beat < 2; beat++) {
				for (int k = 0; k < 3; k++) {
					on.alpha = fading(t, beat * 300 + k * 60, 180, 3) * (beat == 0 ? 1 : .7) * (1 - k * .25);
					halo(on, x, y, 2 + k, DOOR_SHUT);
				}
			}
		} else {
			on.alpha = fading(t, 90, 240, 3) * .9;
			halo(on, x, y, 2, WHITE);
			// A light wipes over the cell, from the top left to the bottom right.
			int wipe = (int) Math.floor((t - 90) / 45);
			if (wipe >= 0 && wipe < 6) {
				on.alpha = .85;
				for (int row = 0; row < CELL; row++) {
					int from = Math.max(0, wipe * 4 - row - 1);
					int to = Math.min(CELL, wipe * 4 - row + 2);
					on.fill(x + from, y + row, to - from, 1, fight ? 0xFFE8505A : WHITE);
				}
			}
		}
		on.alpha = 1;
	}

	/** The red runs out of the cell. */
	private void drain(Pixels on, double t) {
		int step = (int) (t / 60);
		if (step >= 5) {
			return;
		}
		for (Wire.Room room : chart.floor.rooms()) {
			if (cleared(moment.before, room)) {
				int x = x(room);
				int y = y(room);
				int corner = step == 0 ? 1 : 0;
				on.fill(x + corner, y + step * 2, CELL - corner * 2, 1, 0xFFFF7A7F);
				on.fill(x, y + step * 2 + 1, CELL, CELL - step * 2 - 2, FIGHT);
				on.fill(x + 1, y + CELL - 1, CELL - 2, 1, FIGHT);
			}
		}
	}

	/** The bell's sound goes out from the player in two waves and lights up the room it finds. */
	private void echo(Pixels on, double t) {
		if (chart.here != null) {
			double mx = x(chart.here) + CELL / 2.0;
			double my = y(chart.here) + CELL / 2.0;
			int reach = reach();
			for (int y = 0; y < height(); y++) {
				for (int x = 0; x < width(); x++) {
					if (!groundBefore.covers(x, y)) {
						continue;
					}
					double far = Math.hypot(x + .5 - mx, y + .5 - my);
					for (int k = (int) Math.max(0, Math.ceil((far - 1 - SONAR_FROM) / SONAR_PACE)); SONAR_FROM + k * SONAR_PACE <= Math.min(reach, far + 1); k++) {
						double dim = 1 - .6 * k * SONAR_PACE / (reach - SONAR_FROM);
						on.dot(x, y, Colors.alpha(ECHO, fading(t, k * SONAR_STEP, 80, 2) * dim * .5));
						on.dot(x, y, Colors.alpha(Colors.VIOLET, fading(t, SONAR_AGAIN + k * SONAR_STEP, 120, 3) * dim * .9));
					}
				}
			}
		}
		for (NewRoom found : newRooms) {
			int x = x(found.room);
			int y = y(found.room);
			double since = t - heard(found.room);
			on.alpha = fading(since, 0, 400, 4);
			on.cut(x, y, CELL, CELL, Colors.VIOLET);
			for (int k = 0; k < 3; k++) {
				on.alpha = fading(since, 410 + k * 60, 220, 3) * (1 - k * .25);
				halo(on, x, y, 2 + k, Colors.VIOLET);
			}
			on.alpha = 1;
		}
	}

	/** How far the sound goes: at least over the near rooms, and just past the farthest one it finds. */
	private int reach() {
		int reach = 34;
		for (NewRoom found : newRooms) {
			reach = Math.max(reach, (int) Math.ceil(distance(found.room)) + 6);
		}
		return reach;
	}

	/** When the second wave reaches the room. */
	private int heard(Wire.Room room) {
		return (int) (SONAR_AGAIN + Math.max(0, distance(room) - SONAR_FROM) / SONAR_PACE * SONAR_STEP);
	}

	private double distance(Wire.Room room) {
		Wire.Room here = chart.here == null ? room : chart.here;
		return Math.hypot(room.x() - here.x(), room.z() - here.z()) * PITCH;
	}

	/** What lies over the icons: the glint at the corner of the new room, the skull's eyes, the corners of a found one. */
	private void sparkle(Pixels on, double t) {
		if (moment.kind == Kind.MOVE && chart.here != null) {
			int x = x(chart.here);
			int y = y(chart.here);
			if (Chart.fight(chart.here) && chart.here.type().equals("BOSS")) {
				on.alpha = fading(t, 60, 600, 4);
				on.stamp(MapIcons.SOCKETS, 0xFFFFD15C, x + 1, y + 1);
				on.alpha = 1;
			} else if (t >= 200 && t < 450) {
				int step = (int) ((t - 200) / 50);
				int arm = Math.min(step, 4 - step);
				on.fill(x + CELL - arm, y - 1, arm * 2 + 1, 1, WHITE);
				on.fill(x + CELL, y - 1 - arm, 1, arm * 2 + 1, WHITE);
			}
		} else if (moment.kind == Kind.FIND) {
			for (NewRoom found : newRooms) {
				double since = t - heard(found.room) - 410;
				if (since >= 0 && since < 210) {
					int k = 3 + (int) (since / 70);
					int x = x(found.room);
					int y = y(found.room);
					on.dot(x - k, y - k, HERE);
					on.dot(x + CELL + k - 1, y - k, HERE);
					on.dot(x - k, y + CELL + k - 1, HERE);
					on.dot(x + CELL + k - 1, y + CELL + k - 1, HERE);
				}
			}
		}
	}

	/** A square {@code k} pixels outside the cell at x, y, with its corners left open. */
	private static void halo(Pixels on, int x, int y, int k, int color) {
		if (on.alpha <= 0) {
			return;
		}
		int size = CELL + k * 2;
		on.fill(x - k + 1, y - k, size - 2, 1, color);
		on.fill(x - k + 1, y + CELL + k - 1, size - 2, 1, color);
		on.fill(x - k, y - k + 1, 1, size - 2, color);
		on.fill(x + CELL + k - 1, y - k + 1, 1, size - 2, color);
	}
}
