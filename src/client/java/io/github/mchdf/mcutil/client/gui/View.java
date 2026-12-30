package io.github.mchdf.mcutil.client.gui;

/**
 * What a HUD layer needs to know about this frame: the screen in GUI pixels, a clock in seconds that only ever goes
 * forward, how long ago the last frame was, and whether 흔들림 제거 is on.
 */
public record View(int width, int height, double now, double delta, boolean calm) {
}
