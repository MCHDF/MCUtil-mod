package io.github.mchdf.mcutil.dev;

import java.util.Comparator;
import java.util.List;
import java.util.stream.StreamSupport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;

/**
 * For playing the plugin's messages about weapons without the plugin: {@code send WeaponFx} needs to know whom they are
 * about. docs/weapons.md has the item and the messages to try them with.
 */
final class Weapons {
	private Weapons() {
	}

	/** The entity ids of the player, and of the mobs around them, the nearest first. */
	static String ids() {
		return Minecraft.getInstance().player.getId() + " " + near(Mob.class);
	}

	/** The entity ids of arrows and thrown tridents, the nearest first. */
	static String flying() {
		return near(AbstractArrow.class).toString();
	}

	private static List<Integer> near(Class<? extends Entity> kind) {
		LocalPlayer player = Minecraft.getInstance().player;
		return StreamSupport.stream(Minecraft.getInstance().level.entitiesForRendering().spliterator(), false)
				.filter(kind::isInstance)
				.sorted(Comparator.comparingDouble((Entity entity) -> entity.distanceToSqr(player)))
				.map(Entity::getId)
				.toList();
	}
}
