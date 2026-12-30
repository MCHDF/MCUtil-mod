package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.gui.Hud;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.util.Util;

/** Writes down every sound the game plays, to look at a piece without hearing it: by the real clock and, last, by the HUD's. */
final class Ears {
	private static final List<String> HEARD = new ArrayList<>();

	private Ears() {
	}

	static void init() {
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> client.getSoundManager().addListener((sound, events, range) ->
				HEARD.add(String.format(Locale.ROOT, "%.3f %s volume %.3f pitch %.3f %s %s%.2f %.2f %.2f reach %.0f clock %.3f", Util.getNanos() / 1e9,
						sound.getSound().getLocation().getPath(), sound.getVolume(), sound.getPitch(), sound.getSource().getName(),
						sound.isRelative() ? "relative " : "", sound.getX(), sound.getY(), sound.getZ(), range, Hud.now()))));
	}

	static String heard() {
		String text = HEARD.isEmpty() ? "nothing" : String.join("\n     ", HEARD);
		HEARD.clear();
		return text;
	}
}
