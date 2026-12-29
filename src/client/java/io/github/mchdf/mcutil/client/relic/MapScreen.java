package io.github.mchdf.mcutil.client.relic;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Hands the mouse to {@link TornMap} while it is open. The map itself is drawn on the HUD, which stays in sight. */
final class MapScreen extends Screen {
	private final TornMap map;
	/** Whether the relic's key has been let go since it opened the map: only then does it close it again. */
	private boolean released;

	MapScreen(TornMap map) {
		super(Component.literal("찢어진 지도"));
		this.map = map;
		released = !Minecraft.getInstance().options.keySwapOffhand.isDown();
	}

	/** Whether this map is the one in the player's hands. */
	static boolean shows(TornMap map) {
		return Minecraft.getInstance().gui.screen() instanceof MapScreen open && open.map == map;
	}

	@Override
	public void tick() {
		if (!map.usable()) {
			onClose();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean isInGameUi() {
		return true;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (map.pick()) {
			onClose();
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		boolean again = released && minecraft.options.keySwapOffhand.matches(event);
		if (again || minecraft.options.keyInventory.matches(event)) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		released |= minecraft.options.keySwapOffhand.matches(event);
		return super.keyReleased(event);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		minecraft.gui.hud.extractDeferredSubtitles();
	}
}
