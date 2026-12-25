package com.superawesomestuff.inkmagic.client;

import com.superawesomestuff.inkmagic.client.page.PageScreen;
import com.superawesomestuff.inkmagic.page.PageItem;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;

public class InkmagicClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		PageItem.openScreen = page -> Minecraft.getInstance().gui.setScreen(new PageScreen(page, Minecraft.getInstance().player));
	}
}
