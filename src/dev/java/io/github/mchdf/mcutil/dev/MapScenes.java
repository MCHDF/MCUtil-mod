package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.map.MiniMap;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;

/** The minimap on the floor its design shows: standing still, and in each of its four moments. */
public final class MapScenes {
	/** Name, column, row, type and the names of the rooms behind its doors. */
	private static final String[] FLOOR = {"S 2 4 START A", "A 2 3 COMBAT SBC", "B 1 3 COMBAT ATH", "T 0 3 TREASURE B", "C 3 3 COMBAT APD",
			"P 4 3 SHOP C", "D 3 2 COMBAT CEX", "E 3 1 COMBAT DF", "F 4 1 COMBAT EG", "G 5 1 COMBAT FK", "K 5 0 BOSS G", "H 1 2 COMBAT B",
			"X 2 2 SECRET D"};

	private MapScenes() {
	}

	public static void add(Preview preview) {
		still(preview, "map-start", floor("S", "S", "S", false, ""));
		still(preview, "map-calm", floor("C", "SABTC", "SABC", false, ""));
		still(preview, "map-fight", floor("E", "SABTCDE", "SABCD", true, "P"));
		still(preview, "map-shop", floor("P", "SABTCPDEX", "SABCTPDE", true, "P"));
		moment(preview, "map-move", floor("D", "SABTCPD", "SABCTPD", false, "P"), floor("E", "SABTCPDE", "SABCTPD", false, "P"));
		moment(preview, "map-shopping", floor("C", "SABTCPD", "SABCTPD", false, "P"), floor("P", "SABTCPD", "SABCTPD", false, "P"));
		moment(preview, "map-find", floor("D", "SABTCPD", "SABCTPD", false, "P"), floor("D", "SABTCPD", "SABCTPD", true, "P"));
		moment(preview, "map-clear", floor("D", "SABTCPD", "SABCTP", false, "P"), floor("D", "SABTCPD", "SABCTPD", false, "P"));
		moment(preview, "map-boss", floor("G", "SABTCPDEFG", "SABCTPDEFG", false, ""), floor("K", "SABTCPDEFGK", "SABCTPDEFG", false, ""));
	}

	private static void still(Preview preview, String name, Wire.Floor floor) {
		moment(preview, name, floor, floor);
	}

	private static void moment(Preview preview, String name, Wire.Floor before, Wire.Floor after) {
		MiniMap map = new MiniMap();
		map.show(before, -10);
		map.show(after, 0);
		preview.scene(name, map.width(), map.height(), map::paint);
	}

	/** The floor as the plugin would tell it: {@code visited}, {@code cleared} and {@code party} are the rooms' names. */
	static Wire.Floor floor(String here, String visited, String cleared, boolean bell, String party) {
		List<Wire.Room> rooms = new ArrayList<>();
		List<Integer> members = new ArrayList<>();
		int at = -1;
		for (String line : FLOOR) {
			String[] room = line.split(" ");
			boolean seen = visited.contains(room[0]);
			boolean secret = room[3].equals("SECRET");
			boolean behind = !secret && room[4].chars().anyMatch(other -> other != 'X' && visited.indexOf(other) >= 0);
			if (!seen && !behind && !(secret && bell)) {
				continue;
			}
			StringBuilder doors = new StringBuilder();
			for (String other : FLOOR) {
				String[] next = other.split(" ");
				if (room[4].contains(next[0])) {
					int dx = Integer.parseInt(next[1]) - Integer.parseInt(room[1]);
					int dz = Integer.parseInt(next[2]) - Integer.parseInt(room[2]);
					doors.append(dx > 0 ? 'E' : dx < 0 ? 'W' : dz > 0 ? 'S' : 'N');
				}
			}
			boolean fight = room[0].equals(here) && !cleared.contains(here) && (room[3].equals("COMBAT") || room[3].equals("BOSS"));
			if (room[0].equals(here)) {
				at = rooms.size();
			}
			if (party.contains(room[0])) {
				members.add(rooms.size());
			}
			rooms.add(new Wire.Room(Integer.parseInt(room[1]), Integer.parseInt(room[2]), seen || secret ? room[3] : null, seen,
					cleared.contains(room[0]), doors.toString(), fight ? doors.toString() : ""));
		}
		return new Wire.Floor(1, 0, 0, 6, 5, rooms, at, members);
	}
}
