package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.gear.GearSample;
import java.util.List;

/** The equipment window in screen pixels, so draw it with {@code --scale 1}: in its states and on other screens. */
public final class GearScenes {
	private GearScenes() {
	}

	public static void add(Preview preview) {
		for (String state : List.of("main", "powers", "bag", "quit", "novice", "long", "dagger", "creative")) {
			preview.scene("gear-" + state, 1440, 810, (on, t) -> GearSample.draw(on, 3, state, t));
		}
		preview.scene("gear-1280x720", 1280, 720, (on, t) -> GearSample.draw(on, 4, "main", t));
		preview.scene("gear-1920x1080", 1920, 1080, (on, t) -> GearSample.draw(on, 4, "main", t));
		preview.scene("gear-854x480", 854, 480, (on, t) -> GearSample.draw(on, 2, "main", t));
	}
}
