package io.github.mchdf.mcutil.client.fx;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Where an entity is in this picture, between two ticks. {@code yaw} and {@code pitch} count as in {@link Maths#look}:
 * from north to the right, and upwards, in radians.
 */
public record Body(int id, Vec3 feet, double width, double height, double eyeHeight, double yaw, double pitch) {
	/** Where it is by the last tick, for what is done in a tick rather than drawn. */
	public static Body of(Entity entity) {
		return of(entity, 1);
	}

	static Body of(Entity entity, float partial) {
		return new Body(entity.getId(), entity.getPosition(partial), entity.getBbWidth(), entity.getBbHeight(), entity.getEyeHeight(),
				(entity.getViewYRot(partial) + 180) * Maths.RAD, -entity.getViewXRot(partial) * Maths.RAD);
	}

	public Vec3 eye() {
		return feet.add(0, eyeHeight, 0);
	}

	/** The middle of the body, where a blow lands. */
	public Vec3 chest() {
		return feet.add(0, height * .56, 0);
	}

	/** Just above the ground it stands on, where rings lie. */
	public Vec3 floor() {
		return feet.add(0, .05, 0);
	}

	public Vec3 look() {
		return Maths.look(yaw, pitch);
	}

	/** Its look along the ground. */
	public Vec3 ahead() {
		return Maths.look(yaw, 0);
	}
}
