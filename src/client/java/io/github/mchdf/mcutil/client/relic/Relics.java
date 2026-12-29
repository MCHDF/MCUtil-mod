package io.github.mchdf.mcutil.client.relic;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.net.Wire;
import java.util.Map;
import java.util.function.Consumer;

/** Hands what the server says about relics to the effect of each. */
public final class Relics {
	private static final Map<String, Consumer<Wire.RelicFx>> EFFECTS = Map.of(
			"charge_horn", ChargeHorn::hear);

	private Relics() {
	}

	public static void init() {
		Session.on(Wire.RelicFx.class, message -> EFFECTS.getOrDefault(message.relic(), unknown -> {
		}).accept(message));
	}
}
