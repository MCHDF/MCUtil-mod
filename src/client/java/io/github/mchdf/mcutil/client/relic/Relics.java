package io.github.mchdf.mcutil.client.relic;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.net.Wire;
import java.util.Map;
import java.util.function.Consumer;

/** The sixteen relics: what each makes of its key, and what of the server's messages it draws. */
public final class Relics {
	private static final Map<String, Handling> HANDLINGS = Map.ofEntries(
			// The plugin's own eight.
			Map.entry("charge_horn", ChargeHorn.HANDLING),
			Map.entry("gust_rod", Handling.once("gust_rod")),
			Map.entry("echo_shard", Handling.once("echo_shard")),
			Map.entry("thorn_shell", Handling.once("thorn_shell")),
			Map.entry("blood_tear", Handling.once("blood_tear")),
			Map.entry("greed_idol", Handling.once("greed_idol")),
			Map.entry("stopped_clock", Handling.once("stopped_clock")),
			Map.entry("lightning_rod", Handling.aimed("lightning_rod")),
			// The eight that need the mod.
			Map.entry("chain_hook", Handling.aimed("chain_hook")),
			Map.entry("beating_heart", BeatingHeart.HANDLING),
			Map.entry("blood_brush", BloodBrush.HANDLING),
			Map.entry("puppet_string", PuppetString.HANDLING),
			Map.entry("torn_map", TornMap.HANDLING),
			Map.entry("tumbling_weight", TumblingWeight.HANDLING),
			Map.entry("rewind_glass", RewindGlass.HANDLING),
			Map.entry("black_star", Handling.aimed("black_star")));
	private static final Map<String, Consumer<Wire.RelicFx>> EFFECTS = Map.ofEntries(
			// The plugin's own eight.
			Map.entry("charge_horn", ChargeHorn::hear),
			Map.entry("gust_rod", GustRod::hear),
			Map.entry("echo_shard", EchoShard::hear),
			Map.entry("thorn_shell", ThornShell::hear),
			Map.entry("blood_tear", BloodTear::hear),
			Map.entry("greed_idol", GreedIdol::hear),
			Map.entry("stopped_clock", StoppedClock::hear),
			Map.entry("lightning_rod", LightningRod::hear),
			// The eight that need the mod.
			Map.entry("beating_heart", BeatingHeart::hear),
			Map.entry("blood_brush", BloodBrush::hear),
			Map.entry("puppet_string", PuppetString::hear),
			Map.entry("torn_map", TornMap::hear),
			Map.entry("chain_hook", ChainHook::hear),
			Map.entry("tumbling_weight", TumblingWeight::hear),
			Map.entry("rewind_glass", RewindGlass::hear),
			Map.entry("black_star", BlackStar::hear));

	private Relics() {
	}

	/** Whether this is the relic the player wears now. */
	static boolean worn(String relic) {
		Wire.Hud hud = Session.get(Wire.Hud.class);
		return hud != null && hud.relic() != null && hud.relic().id().equals(relic);
	}

	public static void init() {
		new RelicKey(HANDLINGS);
		BloodBrush.init();
		PuppetString.init();
		TornMap.init();
		Session.on(Wire.RelicFx.class, message -> EFFECTS.getOrDefault(message.relic(), unknown -> {
		}).accept(message));
	}
}
