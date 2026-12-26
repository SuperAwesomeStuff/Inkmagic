package com.superawesomestuff.inkmagic.client;

import com.superawesomestuff.inkmagic.client.charm.CharmClient;
import com.superawesomestuff.inkmagic.client.copybook.CopybookScreen;
import com.superawesomestuff.inkmagic.client.echo.EchoRenderer;
import com.superawesomestuff.inkmagic.client.page.DrawingPicture;
import com.superawesomestuff.inkmagic.client.page.Flares;
import com.superawesomestuff.inkmagic.client.page.PageScreen;
import com.superawesomestuff.inkmagic.client.surface.BlockPen;
import com.superawesomestuff.inkmagic.client.surface.InkworkRenderer;
import com.superawesomestuff.inkmagic.copybook.CopybookItem;
import com.superawesomestuff.inkmagic.echo.EchoBlock;
import com.superawesomestuff.inkmagic.page.DrawingTooltip;
import com.superawesomestuff.inkmagic.page.PageItem;
import com.superawesomestuff.inkmagic.spell.Push;
import com.superawesomestuff.inkmagic.surface.InkworkEntity;
import com.superawesomestuff.inkmagic.surface.ShowInkwork;
import com.superawesomestuff.inkmagic.surface.Surfaces;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.core.WritableRegistry;

public class InkmagicClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		PageItem.openScreen = page -> Minecraft.getInstance().gui.setScreen(new PageScreen(page, Minecraft.getInstance().player));
		CopybookItem.openScreen = () -> Minecraft.getInstance().gui.setScreen(new CopybookScreen(Minecraft.getInstance().player));
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Surfaces.INKWORK, InkworkRenderer::new);
		BlockEntityRenderers.register((WritableRegistry<BlockEntityRendererProvider<?, ?>>) BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, EchoBlock.ENTITY, context -> new EchoRenderer());
		ClientPlayNetworking.registerGlobalReceiver(ShowInkwork.TYPE, (packet, context) -> {
			if (context.player().level().getEntity(packet.entity()) instanceof InkworkEntity inkwork) {
				inkwork.show(packet.surface(), packet.strokes());
				BlockPen.arrived(packet);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(Push.TYPE, (push, context) -> context.player().setDeltaMovement(push.on(context.player().getDeltaMovement())));
		BlockPen.register();
		Flares.register();
		ClientTooltipComponentCallback.EVENT.register(image -> image instanceof DrawingTooltip tooltip ? new DrawingPicture(tooltip.drawing()) : null);
		CharmClient.register();
	}
}
