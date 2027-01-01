package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.entrance.Entrances;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.net.QueenActs;
import io.github.mchdf.mcutil.net.Wire;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.StreamSupport;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;

/**
 * The bosses' appearances, with the plugin's part played here. They expect the room of {@code tools/boss-room} and in it one
 * mob, the boss, as {@code tools/boss-film} puts it there.
 */
final class EntranceFilms {
	private static final Map<String, String> NAMES = Map.ofEntries(Map.entry("bog_archer", "늪의 사수"), Map.entry("sand_king", "모래 무덤 왕"),
			Map.entry("slime_lord", "끈적 군주"), Map.entry("gale_caster", "회오리 술사"), Map.entry("swamp_witch", "늪지 마녀"),
			Map.entry("frost_hunter", "서리 사냥꾼"), Map.entry("raid_chief", "약탈단 두목"), Map.entry("fang_priest", "송곳니 대사제"),
			Map.entry("bastion_champion", "성채 투사"), Map.entry("flame_watcher", "화염 감시자"), Map.entry("black_knight", "검은 성의 기사"),
			Map.entry("pale_tree", "창백한 고목"), Map.entry("deep_warden", "심연의 파수꾼"), Map.entry("void_queen", "공허의 여왕"));
	private static final List<String> ABYSS = List.of("black_knight", "pale_tree", "deep_warden");

	private EntranceFilms() {
	}

	/** Plays the scene of a boss: its id, the side the party came in from, and how many seconds of it are over already. */
	static String play(String what) {
		String[] words = what.split(" ");
		String id = words[0];
		Direction toward = words.length > 1 ? Direction.valueOf(words[1].toUpperCase(Locale.ROOT)) : Direction.SOUTH;
		double age = words.length > 2 ? Double.parseDouble(words[2]) : 0;
		List<Integer> bodies = StreamSupport.stream(Minecraft.getInstance().level.entitiesForRendering().spliterator(), false)
				.filter(entity -> entity instanceof Mob && Math.hypot(entity.getX() - 109.5, entity.getZ() - 109.5) < .8 && entity.getY() > -61 && entity.getY() < -52)
				.sorted(Comparator.comparing(Entity::isPassenger)).map(Entity::getId).toList();
		boolean awakened = !bodies.isEmpty() && Minecraft.getInstance().level.getEntity(bodies.getFirst()) instanceof MagmaCube;
		boolean abyss = ABYSS.contains(id);
		Session.accept(new Wire.Boss(null, null, null, 0, 0, 0, 0, List.of(), false, false, false, -1, -1, 0, List.of(), false));
		Wire.Entrance entrance = new Wire.Entrance(id, awakened, bodies, age, Entrances.seconds(id), 109.5, -60, 109.5, toward.getStepX(), toward.getStepZ(),
				99, -61, 99, 21, 9);
		if (id.equals(QueenActs.ID)) {
			QueenFilms.play(entrance);
			return playing();
		}
		Session.accept(entrance);
		Session.accept(new Wire.Boss(id, NAMES.get(id), "INTRO", 600, 600, 1, abyss ? 4 : 2, abyss ? List.of(.75, .5, .25) : List.of(.5), false, false, false,
				-1, 0, 0, List.of(), false));
		return playing();
	}

	private static String playing() {
		return String.format(Locale.ROOT, "playing from %.3f", Hud.now());
	}

	/** How long that scene is. */
	static String seconds(String id) {
		return "seconds " + Entrances.seconds(id);
	}

	/** The boss is dead and the room becomes itself again. */
	static String over() {
		QueenFilms.over();
		return "over";
	}
}
