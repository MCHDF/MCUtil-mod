package io.github.mchdf.mcutil.client.boss;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The skins of all bosses by the plugin's boss id ({@code BossType}). */
final class Skins {
	private static final Map<String, Skin> ALL = new LinkedHashMap<>();

	static {
		ALL.put("bog_archer", new BogArcher());
		ALL.put("sand_king", new SandKing());
		ALL.put("slime_lord", new SlimeLord());
		ALL.put("gale_caster", new GaleCaster());
		ALL.put("swamp_witch", new SwampWitch());
		ALL.put("frost_hunter", new FrostHunter());
		ALL.put("raid_chief", new RaidChief());
		ALL.put("fang_priest", new FangPriest());
		ALL.put("bastion_champion", new BastionChampion());
		ALL.put("flame_watcher", new FlameWatcher());
		ALL.put("black_knight", new BlackKnight());
		ALL.put("pale_tree", new PaleTree());
		ALL.put("deep_warden", new DeepWarden());
	}

	static final List<String> IDS = List.copyOf(ALL.keySet());

	private Skins() {
	}

	/** The boss's skin. A boss this mod does not know yet borrows the first one: its bar is still a bar. */
	static Skin of(String id) {
		return ALL.getOrDefault(id, ALL.get(IDS.getFirst()));
	}
}
