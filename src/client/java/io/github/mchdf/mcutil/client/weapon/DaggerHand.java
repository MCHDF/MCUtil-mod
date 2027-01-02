package io.github.mchdf.mcutil.client.weapon;

import io.github.mchdf.mcutil.MCUtil;
import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.relic.BeatingHeart;
import io.github.mchdf.mcutil.client.relic.Reins;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import org.jspecify.annotations.Nullable;

/** 비도 as an item: what it looks like, whether a dagger is in the hand, and what the mouse does with it. */
public final class DaggerHand {
	private static final Identifier MODEL = MCUtil.id("dagger");
	/** Ticks from one throw to the next while the button is held, as the plugin counts them. */
	private static final int PACE = 6;
	/** And from calling them back to the next throw. */
	private static final int REST = 7;
	/** The player's tick from which on the next can be thrown. */
	private static int next;

	private DaggerHand() {
	}

	private static boolean is(ItemStack item) {
		Weapon weapon = Weapon.of(item);
		return weapon != null && weapon.family() == Family.DAGGER;
	}

	/** The item as it is drawn: 비도 wears the model of a golden sword, for players without the mod. */
	public static ItemStack dressed(ItemStack item) {
		if (!is(item)) {
			return item;
		}
		ItemStack dagger = item.copy();
		dagger.set(DataComponents.ITEM_MODEL, MODEL);
		return dagger;
	}

	/** What is to be seen in the hand of somebody who holds this: nothing while none of their daggers is ready. */
	public static ItemStack held(Entity who, ItemStack item) {
		Daggers daggers = is(item) ? Effects.find(Daggers.class, who.getId()) : null;
		return daggers != null && daggers.ready() == 0 ? ItemStack.EMPTY : item;
	}

	/** The same before the player's own eyes, where the next dagger comes up when one has been thrown. */
	public static ItemStack own(ItemStack item) {
		Daggers daggers = is(item) ? mine() : null;
		return daggers != null && (daggers.ready() == 0 || daggers.tossed()) ? ItemStack.EMPTY : item;
	}

	private static @Nullable Daggers mine() {
		LocalPlayer player = Minecraft.getInstance().player;
		return player == null ? null : Effects.find(Daggers.class, player.getId());
	}

	// ---- what the heart has to know ----

	/** While the button is held the plugin lets one dagger after another go, without another click. */
	static void tick(Minecraft client) {
		if (client.options.keyUse.isDown() && Reins.held() == null) {
			use();
		}
	}

	/** The player uses what they hold, or goes on doing so. If that throws a dagger it is an attack. */
	public static void use() {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || !Session.playing()) {
			return;
		}
		// Somebody who has come back to life counts their ticks anew.
		int wait = next - player.tickCount;
		if (wait > 0 && wait <= REST) {
			return;
		}
		Daggers daggers = Daggers.held(player) == null ? null : mine();
		if (daggers != null && daggers.ready() > 0) {
			next = player.tickCount + PACE;
			BeatingHeart.attack();
		}
	}

	/** The player swings their arm. With a dagger that calls back those that are out, whatever it strikes; a blow at a mob has been told of already. */
	public static void swing() {
		Minecraft client = Minecraft.getInstance();
		Daggers daggers = client.player == null || Daggers.held(client.player) == null ? null : mine();
		if (daggers == null || !daggers.callable()) {
			return;
		}
		next = client.player.tickCount + REST;
		if (!(client.hitResult instanceof EntityHitResult)) {
			BeatingHeart.attack();
		}
	}
}
