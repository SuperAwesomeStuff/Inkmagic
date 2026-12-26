package com.superawesomestuff.inkmagic.client.gametest;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * A screenshot, checked by counting the pixels of a colour in part of it. Nothing compares the screenshots themselves, so
 * without a check like this a test still passes when the thing it takes a picture of isn't drawn at all.
 */
record Pixels(String name, int width, int height, int[] argb) {
	interface Colour {
		boolean matches(int red, int green, int blue);
	}

	static Colour exactly(int rgb) {
		return (r, g, b) -> (r << 16 | g << 8 | b) == rgb;
	}

	static Pixels shoot(ClientGameTestContext context, String name) {
		try (NativeImage image = NativeImage.read(Files.readAllBytes(context.takeScreenshot(name)))) {
			return new Pixels(name, image.getWidth(), image.getHeight(), image.getPixels());
		} catch (IOException e) {
			throw new AssertionError("Couldn't read the screenshot " + name, e);
		}
	}

	int count(int left, int top, int right, int bottom, Colour colour) {
		int count = 0;
		for (int y = top; y < bottom; y++) {
			for (int x = left; x < right; x++) {
				int pixel = this.argb[y * this.width + x];
				if (colour.matches(pixel >> 16 & 0xFF, pixel >> 8 & 0xFF, pixel & 0xFF)) {
					count++;
				}
			}
		}
		return count;
	}

	Pixels shows(String what, int atLeast, Colour colour) {
		return this.shows(what, atLeast, 0, 0, this.width, this.height, colour);
	}

	/** Fails if there are more than this many pixels of a colour. */
	Pixels hides(String what, int atMost, Colour colour) {
		int count = this.count(0, 0, this.width, this.height, colour);
		if (count > atMost) {
			throw new AssertionError(this.name + ".png shouldn't show " + what + ": " + count + " pixels of its colour, not at most " + atMost);
		}
		return this;
	}

	/** Fails unless the box from {@code (left, top)} to {@code (right, bottom)} has at least this many pixels of a colour. */
	Pixels shows(String what, int atLeast, int left, int top, int right, int bottom, Colour colour) {
		int count = this.count(left, top, right, bottom, colour);
		if (count < atLeast) {
			throw new AssertionError(this.name + ".png should show " + what + ": " + count + " pixels of its colour, not " + atLeast);
		}
		return this;
	}
}
