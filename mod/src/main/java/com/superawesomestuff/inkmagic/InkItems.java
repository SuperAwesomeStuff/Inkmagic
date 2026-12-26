package com.superawesomestuff.inkmagic;

import com.mojang.serialization.Codec;
import com.superawesomestuff.inkmagic.charm.Charm;
import com.superawesomestuff.inkmagic.copybook.CopybookItem;
import com.superawesomestuff.inkmagic.copybook.LooseLeafItem;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import com.superawesomestuff.inkmagic.page.PageItem;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

public final class InkItems {
	/** How many page widths of line a full pen draws. A ring with a heart and four marks takes about 6. */
	public static final float FULL_PEN = 40;

	/** For each block of oak leaves, broken or decayed. A tree has about 50. */
	private static final float GALL_CHANCE = 0.06F;

	public static final DataComponentType<PageDrawing> DRAWING = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Inkmagic.id("drawing"),
		DataComponentType.<PageDrawing>builder().persistent(PageDrawing.CODEC).networkSynchronized(PageDrawing.STREAM_CODEC).build());
	public static final DataComponentType<Charm> CHARM = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Inkmagic.id("charm"),
		DataComponentType.<Charm>builder().persistent(Charm.CODEC).networkSynchronized(Charm.STREAM_CODEC).ignoreSwapAnimation().build());
	public static final DataComponentType<Float> INK = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Inkmagic.id("ink"),
		DataComponentType.<Float>builder().persistent(Codec.floatRange(0, FULL_PEN)).networkSynchronized(ByteBufCodecs.FLOAT).build());

	public static final Item OAK_GALL = register("oak_gall", Item::new, new Item.Properties());
	public static final Item INK_BOTTLE = register("ink_bottle", Item::new, new Item.Properties().stacksTo(16));
	public static final Item PAGE = register("page", PageItem::new, new Item.Properties().stacksTo(16));
	public static final Item PEN = register("pen", PenItem::new, new Item.Properties().stacksTo(1).component(INK, 0F));

	public static final Item COPYBOOK = register("copybook", CopybookItem::new, new Item.Properties().stacksTo(1));
	public static final Item LOOSE_LEAF = register("loose_leaf", properties -> new LooseLeafItem(properties, false), new Item.Properties().stacksTo(16));

	/** Teaches a forbidden heart. */
	public static final Item SCORCHED_LEAF = register("scorched_leaf", properties -> new LooseLeafItem(properties, true), new Item.Properties().stacksTo(16).rarity(Rarity.RARE));

	private InkItems() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Inkmagic.id("inkmagic"), FabricCreativeModeTab.builder()
			.title(Component.translatable("itemGroup.inkmagic"))
			.icon(() -> new ItemStack(PEN))
			.displayItems((params, out) -> {
				out.accept(PEN);
				out.accept(PAGE);
				out.accept(INK_BOTTLE);
				out.accept(OAK_GALL);
				out.accept(COPYBOOK);
				out.accept(LOOSE_LEAF);
				out.accept(SCORCHED_LEAF);
			}).build());
		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			if (Blocks.OAK_LEAVES.getLootTable().filter(key::equals).isPresent() && source.isBuiltin()) {
				table.withPool(LootPool.lootPool().add(LootItem.lootTableItem(OAK_GALL)).when(LootItemRandomChanceCondition.randomChance(GALL_CHANCE)));
			}
		});
	}

	/** What the player's pen can draw with, counting the bottles that would refill it. */
	public static float inkWithin(Player player) {
		if (player.hasInfiniteMaterials()) {
			return Float.MAX_VALUE;
		}
		ItemStack pen = player.getMainHandItem().is(PEN) ? player.getMainHandItem() : player.getOffhandItem();
		return pen.getOrDefault(INK, 0F) + player.getInventory().countItem(INK_BOTTLE) * FULL_PEN;
	}

	/** Takes ink from the pen in hand, and refills it from bottles the player carries. Changes nothing if there isn't enough. */
	public static boolean spendInk(ServerPlayer player, float amount) {
		if (amount <= 0 || player.hasInfiniteMaterials()) {
			return true;
		}
		ItemStack pen = player.getMainHandItem().is(PEN) ? player.getMainHandItem() : player.getOffhandItem();
		if (!pen.is(PEN)) {
			return false;
		}
		float ink = pen.getOrDefault(INK, 0F);
		int bottles = (int) Math.ceil(Math.max(0, amount - ink) / FULL_PEN);
		if (player.getInventory().countItem(INK_BOTTLE) < bottles) {
			player.sendOverlayMessage(Component.translatable("inkmagic.pen.dry"));
			return false;
		}
		for (int i = 0; i < bottles; i++) {
			player.getInventory().clearOrCountMatchingItems(stack -> stack.is(INK_BOTTLE), false, 1, player.inventoryMenu.getCraftSlots());
			player.getInventory().placeItemBackInInventory(new ItemStack(Items.GLASS_BOTTLE), Prediction.SERVER_ONLY);
		}
		pen.set(INK, Math.clamp(ink + bottles * FULL_PEN - amount, 0, FULL_PEN));
		return true;
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Inkmagic.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}
}
