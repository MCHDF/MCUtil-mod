package io.github.mchdf.mcutil.client.weapon;

import com.google.common.collect.MapMaker;
import io.github.mchdf.mcutil.client.fx.Light;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jspecify.annotations.Nullable;

/** A dungeon weapon of one of the six tiers. The higher the tier, the stronger its light. */
public record Weapon(Family family, int tier) {
	private static final int TIERS = 6;
	/** 낡은, 벼린, 명장의, 전승의, 신화의, 태초의: the plugin's colours. */
	private static final int[] COLORS = {0xC6CAD4, 0x6E8BFF, 0xFFE24F, 0xFFA51F, 0xFF4B45, 0xFF62E4};
	private static final double[] FORCES = {.30, .45, .75, 1, 1.25, 1.5};
	/** What the plugin wrote on items seen before, so it is not taken apart again for every picture. */
	private static final Map<CustomData, Optional<Weapon>> KNOWN = new MapMaker().weakKeys().makeMap();

	/** The weapon this item is, or null. */
	public static @Nullable Weapon of(ItemStack item) {
		CustomData data = item.get(DataComponents.CUSTOM_DATA);
		return data == null ? null : KNOWN.computeIfAbsent(data, Weapon::read).orElse(null);
	}

	/** The plugin writes "family;tier;trait,trait" (its {@code WeaponSpec}). */
	private static Optional<Weapon> read(CustomData data) {
		String[] parts = data.copyTag().getCompoundOrEmpty("PublicBukkitValues").getStringOr("mcutil:dungeon_weapon", "").split(";");
		if (parts.length < 2 || !parts[1].matches("\\d")) {
			return Optional.empty();
		}
		return Optional.ofNullable(of(parts[0], Integer.parseInt(parts[1])));
	}

	/** The weapon with the plugin's name for its family, or null if there is no such weapon. */
	static @Nullable Weapon of(String family, int tier) {
		Family known = Family.of(family);
		return known == null || tier < 1 || tier > TIERS ? null : new Weapon(known, tier);
	}

	/** The tier's colour as on a screen. */
	int color() {
		return COLORS[tier - 1];
	}

	/** The tier's colour as light, {@code k} times as strong. */
	Light tone(double k) {
		return Light.of(color(), k);
	}

	/** How much there is of its effects: .3 for the lowest tier, 1 for the fourth, 1.5 for the highest. */
	double force() {
		return FORCES[tier - 1];
	}

	/** 0 for the first two tiers, 1 for the next two, 2 for the highest. */
	int rank() {
		return (tier - 1) / 2;
	}
}
