package io.github.mchdf.mcutil.client.weapon;

import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/** A weapon that is being drawn, raised or charged. */
final class Using {
	private static final double TICKS = 20;
	private static final int BACK = 0x8C150B0F;
	private static final int FULL = 0xFFFFFFFF;

	private Using() {
	}

	/** The weapon somebody is holding ready right now, or null. */
	static @Nullable Weapon weapon(LivingEntity who) {
		return who.isUsingItem() ? Weapon.of(who.getUseItem()) : null;
	}

	/** For how many seconds they have held this weapon ready, or −1 if they do not. */
	static double seconds(int who, Weapon weapon) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || !(client.level.getEntity(who) instanceof LivingEntity living) || !weapon.equals(weapon(living))) {
			return -1;
		}
		return living.getTicksUsingItem(client.getDeltaTracker().getGameTimeDeltaPartialTick(false)) / TICKS;
	}

	/** A ring around the crosshair that says how far a bow is drawn or a shot is charged. */
	static void gauge(View view, Pixels px, double k, int color) {
		double x = view.width() / 2.0;
		double y = view.height() / 2.0;
		px.arc(x, y, 11, 0, Math.PI * 2, 2, BACK);
		px.arc(x, y, 11, -Math.PI / 2, -Math.PI / 2 + Math.PI * 2 * k, 2, k >= 1 ? FULL : 0xFF000000 | color);
	}
}
