package io.github.mchdf.mcutil.client.weapon;

import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.mixin.AbstractArrowAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;

/** Effects of arrows and tridents the server has already spoken of but not yet shown. */
final class Flights {
	private static final int PATIENCE = 20;

	private record Expected(int id, Effect effect, int until) {
	}

	private static final List<Expected> EXPECTED = new ArrayList<>();
	private static int now;

	private Flights() {
	}

	/** Starts the effect as soon as its arrow or trident is there. */
	static void expect(int id, Effect effect) {
		EXPECTED.add(new Expected(id, effect, now + PATIENCE));
	}

	/** Once a tick. */
	static void look(ClientLevel level) {
		now++;
		EXPECTED.removeIf(one -> {
			if (level.getEntity(one.id) == null) {
				return now > one.until;
			}
			Effects.start(one.effect, one.id);
			return true;
		});
	}

	/** Whether an arrow or a trident sticks in a block. */
	static boolean stuck(int id) {
		return Minecraft.getInstance().level.getEntity(id) instanceof AbstractArrow arrow && ((AbstractArrowAccessor) arrow).callIsInGround();
	}

	/** Whether a trident is on its way back to whoever threw it. */
	static boolean returning(int id) {
		return Minecraft.getInstance().level.getEntity(id) instanceof AbstractArrow arrow && arrow.isNoPhysics();
	}

	static void clear() {
		EXPECTED.clear();
	}
}
