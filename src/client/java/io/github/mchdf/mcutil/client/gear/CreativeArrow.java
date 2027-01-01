package io.github.mchdf.mcutil.client.gear;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.gui.Canvas;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

/**
 * The arrow beside the creative inventory that leads to the equipment window. It is there in the dungeon only. The
 * window has an arrow back, {@link GearView#CREATIVE}.
 */
final class CreativeArrow extends AbstractButton {
	/** The button on its canvas, which has room for the rim around it. */
	private static final Area BOX = new Area(2, 2, 20, 34);
	private static final int WIDTH = BOX.w() + 4;
	private static final int HEIGHT = BOX.h() + 4;
	private static final int ARROW = 13;
	/** The size of the creative inventory without its tabs; it is in the middle of the screen. */
	private static final int INVENTORY_WIDTH = 195;
	private static final int INVENTORY_HEIGHT = 136;
	/** From the inventory to the button, and from its upper edge down to it. */
	private static final int GAP = 6;
	private static final int DOWN = 44;
	/** The list of effects beside the inventory: how high one is, how far apart they are, and how far the last of many is down. */
	private static final int EFFECT = 32;
	private static final int EFFECT_STEP = 33;
	private static final int EFFECTS_MOST = 132;
	private static final int EFFECTS_GAP = 4;

	private final CreativeModeInventoryScreen screen;
	private final Canvas canvas = new Canvas("gear/creative_arrow", WIDTH, HEIGHT);
	private boolean painted;
	private boolean lit;

	private CreativeArrow(CreativeModeInventoryScreen screen) {
		super(0, 0, WIDTH, HEIGHT, Component.literal("던전 장비창"));
		this.screen = screen;
		place();
	}

	static void listen() {
		// A change of the window's size takes all buttons away and then gets here, for this screen even twice.
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof CreativeModeInventoryScreen creative
					&& Screens.getWidgets(screen).stream().noneMatch(CreativeArrow.class::isInstance)) {
				CreativeArrow arrow = new CreativeArrow(creative);
				Screens.getWidgets(screen).add(arrow);
				ScreenEvents.beforeExtract(screen).register((on, graphics, mouseX, mouseY, delta) -> arrow.place());
				ScreenEvents.remove(screen).register(on -> arrow.canvas.close());
			}
		});
	}

	/** Keeps it where there is room: the game lists the effects the player has in the same place. */
	private void place() {
		visible = Session.playing();
		int top = (screen.height - INVENTORY_HEIGHT) / 2;
		int down = Math.max(DOWN, effectsEnd() + EFFECTS_GAP);
		setPosition((screen.width - INVENTORY_WIDTH) / 2 + INVENTORY_WIDTH + GAP, Math.min(top + down, screen.height - HEIGHT));
	}

	/** How far down the list of effects goes, from the upper edge of the inventory. */
	private int effectsEnd() {
		int effects = screen.showsActiveEffects() ? Minecraft.getInstance().player.getActiveEffects().size() : 0;
		return effects == 0 ? 0 : Math.min((effects - 1) * EFFECT_STEP, EFFECTS_MOST) + EFFECT;
	}

	@Override
	public void onPress(InputWithModifiers input) {
		Minecraft.getInstance().gui.setScreen(new GearScreen());
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		if (!painted || lit != isHoveredOrFocused()) {
			painted = true;
			lit = isHoveredOrFocused();
			canvas.paint(on -> GearPaint.arrow(on, BOX, ARROW, true, lit));
		}
		canvas.draw(graphics, getX(), getY());
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
