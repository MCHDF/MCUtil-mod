package io.github.mchdf.mcutil.client.shop;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import io.github.mchdf.mcutil.client.Link;
import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.Settings;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.net.Wire;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;

/**
 * The dungeon merchant's {@link ShopWindow} on the game's screen. The plugin opens and closes it with
 * {@link Wire.Shop}; when the player closes it, or something else takes its place, the plugin hears of it.
 */
public final class ShopScreen extends Screen {
	/** The window the player closed last. A message about it may still be on its way and must not bring it back. */
	private static int closed = -1;
	private static boolean rehearsed;

	private final ShopWindow window;
	private final ScreenStage stage = new ScreenStage();
	private final OpeningSounds sounds;
	/** The window's keys that are down: holding one must neither buy twice nor skip the opening. */
	private final IntSet held = new IntOpenHashSet();
	private boolean closedByServer;

	private ShopScreen(Wire.Shop shop) {
		super(Component.literal("던전 상점"));
		String closeKey = minecraft.options.keyInventory.getTranslatedKeyMessage().getString();
		window = new ShopWindow(shop, frame(minecraft), Settings.calm(), closeKey, Link::send);
		sounds = new OpeningSounds(window);
		if (InputConstants.isKeyDown(InputConstants.KEY_SPACE)) {
			held.add(InputConstants.KEY_SPACE);
		}
	}

	public static void register() {
		ScreenStage.init();
		Session.on(Wire.Dungeon.class, ShopScreen::rehearse);
		Session.on(Wire.Shop.class, ShopScreen::show);
		Session.on(Wire.ShopResult.class, result -> {
			if (Minecraft.getInstance().gui.screen() instanceof ShopScreen screen) {
				screen.window.result(result);
			}
		});
		Session.onLeave(() -> {
			if (Minecraft.getInstance().gui.screen() instanceof ShopScreen screen) {
				screen.closeByServer();
			}
			// A server that started anew counts its windows from the beginning.
			closed = -1;
		});
	}

	private static void rehearse(Wire.Dungeon dungeon) {
		if (!rehearsed && dungeon.in()) {
			rehearsed = true;
			Frame frame = frame(Minecraft.getInstance());
			Util.backgroundExecutor().execute(() -> ShopWindow.rehearse(frame));
		}
	}

	private static void show(Wire.Shop shop) {
		Minecraft minecraft = Minecraft.getInstance();
		ShopScreen open = minecraft.gui.screen() instanceof ShopScreen screen ? screen : null;
		if (open != null && open.window.id() == shop.id()) {
			if (shop.open()) {
				open.window.update(shop);
			} else {
				open.closeByServer();
			}
		} else if (shop.open() && shop.id() != closed) {
			minecraft.gui.setScreen(new ShopScreen(shop));
		}
	}

	private static Frame frame(Minecraft minecraft) {
		Window window = minecraft.getWindow();
		return Frame.fit(window.getWidth(), window.getHeight());
	}

	private void closeByServer() {
		closedByServer = true;
		onClose();
	}

	@Override
	protected void init() {
		if (window.resize(frame(minecraft))) {
			stage.close();
		}
	}

	@Override
	public void removed() {
		stage.close();
		if (!closedByServer) {
			closed = window.id();
			Link.send(new Wire.ShopClose(window.id()));
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	/** The window brings its own background. */
	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		window.step(Hud.now(), Settings.calm());
		sounds.step(window.opened());
		stage.draw(graphics, window);
		if (window.clickable()) {
			graphics.requestCursor(CursorTypes.POINTING_HAND);
		}
	}

	// ---- input --------------------------------------------------------------------------------------------

	@Override
	public void mouseMoved(double x, double y) {
		double scale = minecraft.getWindow().getGuiScale();
		window.hover(x * scale, y * scale);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			double scale = minecraft.getWindow().getGuiScale();
			answer(window.click(event.x() * scale, event.y() * scale));
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isEscape() || minecraft.options.keyInventory.matches(event)) {
			onClose();
			return true;
		}
		boolean known = event.isLeft() || event.isRight() || event.isUp() || event.isDown() || event.isCycleFocus() || event.isSelection();
		if (known && held.add(event.key()) && !window.skip()) {
			answer(act(event));
		}
		return known;
	}

	private ShopWindow.Answer act(KeyEvent event) {
		if (event.isSelection()) {
			return window.buy();
		}
		if (event.isUp() || event.isDown()) {
			return window.toggleToken();
		}
		return window.move(event.isLeft() || event.isCycleFocus() && event.hasShiftDown() ? -1 : 1);
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		held.remove(event.key());
		return true;
	}

	private void answer(ShopWindow.Answer answer) {
		switch (answer) {
			case PICKED -> minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.4f, .12f));
			case REFUSED -> minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1, .5f));
			case CLOSE -> onClose();
			case NOTHING -> {
			}
		}
	}
}
