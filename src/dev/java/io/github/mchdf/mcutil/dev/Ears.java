package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.sound.Voice;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.util.Util;

/**
 * Writes down every sound the game plays, to look at a piece without hearing it or to put its sounds together: by the real clock and,
 * last, by the HUD's. The mod's own may change while they are heard. What becomes of them follows by the HUD's clock: {@code |} the
 * second, volume, pitch and place, or {@code | second end}.
 */
final class Ears {
	/** Whatever is older than this is over. */
	private static final double LONGEST = 40;
	private static final List<Heard> HEARD = new ArrayList<>();

	private static final class Heard {
		private final SoundInstance sound;
		private final double began = Hud.now();
		private final StringBuilder text;
		private String now;
		private boolean over;

		private Heard(SoundInstance sound, float range) {
			this.sound = sound;
			now = state(sound);
			text = new StringBuilder(String.format(Locale.ROOT, "%.3f %s volume %.3f pitch %.3f %s %s%.2f %.2f %.2f reach %.0f clock %.3f", Util.getNanos() / 1e9,
					sound.getSound().getLocation().getPath(), sound.getVolume(), sound.getPitch(), sound.getSource().getName(),
					sound.isRelative() ? "relative " : "", sound.getX(), sound.getY(), sound.getZ(), range, began));
			over = !(sound instanceof Voice);
		}

		private void look() {
			if (over || !(sound instanceof Voice voice)) {
				return;
			}
			// By the real clock it may be over already, while a film of it is still far from there.
			if (!voice.isStopped() && !Minecraft.getInstance().getSoundManager().isActive(voice)) {
				voice.tick();
			}
			over = voice.isStopped() || Hud.now() > began + LONGEST;
			String next = state(voice);
			if (voice.isStopped()) {
				text.append(String.format(Locale.ROOT, " | %.3f end", Hud.now()));
			} else if (!next.equals(now)) {
				text.append(String.format(Locale.ROOT, " | %.3f %s", Hud.now(), next));
				now = next;
			}
		}

		private static String state(SoundInstance sound) {
			return String.format(Locale.ROOT, "%.3f %.3f %.2f %.2f %.2f", sound.getVolume(), sound.getPitch(), sound.getX(), sound.getY(), sound.getZ());
		}
	}

	private Ears() {
	}

	static void init() {
		ClientLifecycleEvents.CLIENT_STARTED.register(client -> client.getSoundManager().addListener((sound, events, range) -> HEARD.add(new Heard(sound, range))));
		ClientTickEvents.END_CLIENT_TICK.register(client -> HEARD.forEach(Heard::look));
	}

	static String heard() {
		String text = HEARD.isEmpty() ? "nothing" : HEARD.stream().map(one -> one.text).collect(Collectors.joining("\n     "));
		HEARD.clear();
		return text;
	}
}
