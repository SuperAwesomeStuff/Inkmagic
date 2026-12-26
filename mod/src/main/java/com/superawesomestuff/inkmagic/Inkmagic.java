package com.superawesomestuff.inkmagic;

import com.superawesomestuff.inkmagic.charm.Charms;
import com.superawesomestuff.inkmagic.copybook.Copybook;
import com.superawesomestuff.inkmagic.echo.EchoBlock;
import com.superawesomestuff.inkmagic.page.Flare;
import com.superawesomestuff.inkmagic.page.Pages;
import com.superawesomestuff.inkmagic.spell.Push;
import com.superawesomestuff.inkmagic.surface.Surfaces;
import com.superawesomestuff.inkmagic.threshold.Thresholds;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Inkmagic implements ModInitializer {
	public static final String MOD_ID = "inkmagic";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		Rules.register();
		InkItems.register();
		PayloadTypeRegistry.clientboundPlay().register(Push.TYPE, Push.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Flare.TYPE, Flare.CODEC);
		Copybook.register();
		EchoBlock.register();
		Pages.register();
		Surfaces.register();
		Charms.register();
		Thresholds.register();
		LOGGER.info("Inkmagic loaded");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
