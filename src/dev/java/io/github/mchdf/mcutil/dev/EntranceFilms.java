package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.net.Wire;
import java.util.List;
import java.util.Locale;
import java.util.stream.StreamSupport;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

/**
 * The bosses' appearances, with the plugin's part played here. They expect the room of {@code tools/boss-room} and in it one
 * mob, the boss, as {@code tools/boss-film} puts it there.
 */
final class EntranceFilms {
	private EntranceFilms() {
	}

	private static String play(String id, String name, double seconds, boolean abyss) {
		List<Integer> bodies = StreamSupport.stream(Minecraft.getInstance().level.entitiesForRendering().spliterator(), false)
				.filter(entity -> entity instanceof Mob).map(Entity::getId).toList();
		Session.accept(new Wire.Boss(null, null, null, 0, 0, 0, 0, List.of(), false, false, false, -1, -1, 0, List.of(), false));
		Session.accept(new Wire.Entrance(id, bodies, 0, seconds, 109.5, -60, 109.5, 0, 1, 99, -61, 99, 21, 9));
		Session.accept(new Wire.Boss(id, name, "INTRO", 600, 600, 1, abyss ? 4 : 2, abyss ? List.of(.75, .5, .25) : List.of(.5), false, false, false,
				-1, 0, 0, List.of(), false));
		return String.format(Locale.ROOT, "playing from %.3f", Hud.now());
	}

	static String sandKing() {
		return play("sand_king", "모래 무덤 왕", 7.3, false);
	}

	static String blackKnight() {
		return play("black_knight", "검은 성의 기사", 7.4, true);
	}

	static String paleTree() {
		return play("pale_tree", "창백한 고목", 6.8, true);
	}

	/** The boss is dead and the room becomes itself again. */
	static String over() {
		Session.accept(new Wire.Entrance(null, List.of(), 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
		return "over";
	}
}
