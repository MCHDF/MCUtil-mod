package io.github.mchdf.mcutil.client.gui;

import io.github.mchdf.mcutil.MCUtil;
import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.Settings;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/** The dungeon's HUD: a pile of layers drawn below the chat while the player is inside, and the vanilla parts it replaces. */
public final class Hud {
	/** One part of the HUD. */
	public interface Layer {
		void draw(GuiGraphicsExtractor graphics, View view);
	}

	private static final List<Layer> LAYERS = new ArrayList<>();
	private static DoubleSupplier clock = () -> Util.getNanos() / 1e9;
	private static double last;

	private Hud() {
	}

	/** Adds a layer on top of those added before. It is drawn only while {@link Session#playing}. */
	public static void add(Layer layer) {
		LAYERS.add(layer);
	}

	/** Leaves a vanilla part out ({@link VanillaHudElements}) while {@code when} holds. */
	public static void hide(Identifier element, BooleanSupplier when) {
		HudElementRegistry.replaceElement(element, original -> (graphics, delta) -> {
			if (!when.getAsBoolean()) {
				original.extractRenderState(graphics, delta);
			}
		});
	}

	/** Moves a vanilla part {@code by} GUI pixels up while {@code when} holds. */
	public static void raise(Identifier element, int by, BooleanSupplier when) {
		HudElementRegistry.replaceElement(element, original -> (graphics, delta) -> {
			graphics.pose().pushMatrix();
			graphics.pose().translate(0, when.getAsBoolean() ? -by : 0);
			original.extractRenderState(graphics, delta);
			graphics.pose().popMatrix();
		});
	}

	/** Seconds since some moment before the game started; the clock everything on screen moves by. */
	public static double now() {
		return clock.getAsDouble();
	}

	/** Runs everything on another clock, to film it at a steady pace. */
	public static void clock(DoubleSupplier clock) {
		Hud.clock = clock;
	}

	public static void init() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, MCUtil.id("dungeon"), Hud::draw);
	}

	private static void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		double now = now();
		View view = new View(graphics.guiWidth(), graphics.guiHeight(), now, Math.min(.1, now - last), Settings.calm());
		last = now;
		if (Session.playing()) {
			for (Layer layer : LAYERS) {
				graphics.nextStratum();
				layer.draw(graphics, view);
			}
		}
	}
}
