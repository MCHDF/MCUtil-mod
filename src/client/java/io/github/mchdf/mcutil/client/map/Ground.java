package io.github.mchdf.mcutil.client.map;

import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;

/** The ragged dark ground under some of the rooms and the bright line around it, as pixels of the map. */
final class Ground {
	private final int width;
	private final int height;
	private final boolean[] ground;
	private final boolean[] line;

	Ground(Wire.Floor floor, Collection<Wire.Room> rooms) {
		width = MiniMap.width(floor);
		height = MiniMap.height(floor);
		ground = new boolean[width * height];
		for (Wire.Room room : rooms) {
			int x = MiniMap.left(floor, room);
			int y = MiniMap.top(floor, room);
			int seed = room.x() * 5 + room.z() * 17;
			fill(x - 1, y, 17, 15);
			fill(x, y - 1, 15, 17);
			for (int i = 0; i < 3; i++) {
				int along = x + 1 + i * 5;
				fill(along + random(seed + i, 3), y + 16, 1 + random(seed + i + 4, 2), 1 + random(seed + i + 8, 3));
				fill(along + random(seed + i + 12, 3), y - 2, 2, 1);
			}
			fill(x - 2, y + 3 + random(seed + 20, 7), 1, 3);
			fill(x + 16, y + 3 + random(seed + 21, 7), 1, 3);
		}
		line = line();
	}

	private void fill(int x, int y, int w, int h) {
		for (int j = Math.max(0, y); j < Math.min(height, y + h); j++) {
			for (int i = Math.max(0, x); i < Math.min(width, x + w); i++) {
				ground[j * width + i] = true;
			}
		}
	}

	/** The same whole number from 0 up to {@code below} for the same {@code n}, so a room's edge never changes. */
	private static int random(int n, int below) {
		double wild = Math.sin(n * 127.1 + 11.7) * 43758.5453;
		return (int) ((wild - Math.floor(wild)) * below);
	}

	/** What touches the ground from outside. Gaps enclosed by rooms are not outside and get no line. */
	private boolean[] line() {
		boolean[] line = new boolean[width * height];
		boolean[] seen = new boolean[width * height];
		Deque<Integer> open = new ArrayDeque<>();
		seen[0] = true;
		open.push(0);
		while (!open.isEmpty()) {
			int at = open.pop();
			int x = at % width;
			int y = at / width;
			for (int side = 0; side < 4; side++) {
				int nx = x + (side == 0 ? 1 : side == 1 ? -1 : 0);
				int ny = y + (side == 2 ? 1 : side == 3 ? -1 : 0);
				if (nx < 0 || ny < 0 || nx >= width || ny >= height) {
					continue;
				}
				int next = ny * width + nx;
				if (ground[next]) {
					line[at] = true;
				} else if (!seen[next]) {
					seen[next] = true;
					open.push(next);
				}
			}
		}
		return line;
	}

	boolean covers(int x, int y) {
		return ground[y * width + x];
	}

	void drawGround(Pixels on, int color) {
		draw(on, ground, color);
	}

	void drawLine(Pixels on, int color) {
		draw(on, line, color);
	}

	private void draw(Pixels on, boolean[] mask, int color) {
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				if (mask[y * width + x]) {
					on.dot(x, y, color);
				}
			}
		}
	}
}
