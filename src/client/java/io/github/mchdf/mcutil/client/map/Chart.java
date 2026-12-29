package io.github.mchdf.mcutil.client.map;

import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** One state of the floor as the server described it, with its rooms by their cell on the grid. */
public final class Chart {
	/** A doorway between two known rooms, seen from the western or northern one. */
	public record Link(Wire.Room from, Wire.Room to, boolean east, boolean shut) {
		boolean touches(Wire.@Nullable Room room) {
			return room != null && (same(from, room) || same(to, room));
		}

		/** The wall between them is still up: one of them is a secret room that was only heard of. */
		boolean cracked() {
			return found(from) || found(to);
		}
	}

	public final Wire.Floor floor;
	public final Wire.@Nullable Room here;
	public final List<Link> links = new ArrayList<>();
	private final Map<Integer, Wire.Room> rooms = new HashMap<>();
	private final Set<Integer> party = new HashSet<>();

	public Chart(Wire.Floor floor) {
		this.floor = floor;
		for (Wire.Room room : floor.rooms()) {
			rooms.put(cell(room.x(), room.z()), room);
		}
		here = floor.here() < 0 ? null : floor.rooms().get(floor.here());
		for (int index : floor.party()) {
			Wire.Room room = floor.rooms().get(index);
			party.add(cell(room.x(), room.z()));
		}
		for (Wire.Room room : floor.rooms()) {
			link(room, rooms.get(cell(room.x() + 1, room.z())), 'E', 'W');
			link(room, rooms.get(cell(room.x(), room.z() + 1)), 'S', 'N');
		}
	}

	private void link(Wire.Room from, Wire.@Nullable Room to, char out, char back) {
		// A cracked wall is only known from the secret room's side.
		if (to != null && (from.doors().indexOf(out) >= 0 || to.doors().indexOf(back) >= 0)) {
			links.add(new Link(from, to, out == 'E', from.shut().indexOf(out) >= 0 || to.shut().indexOf(back) >= 0));
		}
	}

	private static int cell(int x, int z) {
		return z * 1000 + x;
	}

	/** This state's word on a room that may come from another one. */
	Wire.@Nullable Room find(Wire.Room room) {
		return rooms.get(cell(room.x(), room.z()));
	}

	boolean knows(Wire.Room room) {
		return find(room) != null;
	}

	boolean party(Wire.Room room) {
		return party.contains(cell(room.x(), room.z()));
	}

	public boolean here(Wire.Room room) {
		return here != null && same(here, room);
	}

	static boolean same(Wire.Room a, Wire.Room b) {
		return a.x() == b.x() && a.z() == b.z();
	}

	/** A secret room the bell has told of and nobody has entered. */
	static boolean found(Wire.Room room) {
		return !room.visited() && "SECRET".equals(room.type());
	}

	/** Somebody has been there and what lives in it still stands. */
	static boolean fight(Wire.Room room) {
		return room.visited() && !room.cleared() && ("COMBAT".equals(room.type()) || "BOSS".equals(room.type()));
	}
}
