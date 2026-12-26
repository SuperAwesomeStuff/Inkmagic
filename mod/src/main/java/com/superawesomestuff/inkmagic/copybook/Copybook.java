package com.superawesomestuff.inkmagic.copybook;

import com.mojang.serialization.Codec;
import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.reading.Inkwork;
import com.superawesomestuff.inkmagic.reading.Symbol;
import com.superawesomestuff.inkmagic.spell.Forbidden;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

/** Which symbols a player has met. It only fills their copybook: a symbol works for anyone who can draw it. */
public final class Copybook {
	/** Enough for a first spell: something that burns, something that pushes, and a way to aim and to spread both. */
	private static final Set<Symbol> FIRST = Set.of(Symbol.EMBER, Symbol.GALE, Symbol.LANCE, Symbol.BLOOM);
	private static final float LEAF_CHANCE = 0.3F, SCORCHED_CHANCE = 0.2F;
	/** Places where someone could have left a page behind. */
	private static final Set<String> OLD_CHESTS = Set.of("abandoned_mineshaft", "ancient_city", "desert_pyramid", "igloo_chest", "jungle_temple", "pillager_outpost", "shipwreck_supply",
		"simple_dungeon", "stronghold_corridor", "stronghold_library", "underwater_ruin_big", "village/village_cartographer", "village/village_temple", "woodland_mansion");

	/** Places that are hard to come back from. */
	private static final Set<String> DEADLY_CHESTS = Set.of("ancient_city", "bastion_treasure", "end_city_treasure", "woodland_mansion");

	/** By name, and without the ones this version doesn't have, so that no change to the symbols can empty a copybook. */
	private static final Codec<Set<Symbol>> CODEC = Codec.STRING.listOf().xmap(
		names -> Arrays.stream(Symbol.values()).filter(symbol -> names.contains(symbol.name())).collect(Collectors.toUnmodifiableSet()),
		symbols -> symbols.stream().map(Symbol::name).sorted().toList());
	private static final AttachmentType<Set<Symbol>> FOUND = AttachmentRegistry.create(Inkmagic.id("found_symbols"), builder -> builder
		.persistent(CODEC).copyOnDeath()
		.syncWith(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(Symbol.values().length)).map(
			ids -> ids.stream().map(id -> Symbol.values()[Math.floorMod(id, Symbol.values().length)]).collect(Collectors.toUnmodifiableSet()),
			symbols -> symbols.stream().map(Symbol::ordinal).toList()), AttachmentSyncPredicate.targetOnly()));

	private Copybook() {
	}

	public static void register() {
		Trials.register();
		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			// Not only the built-in tables: vanilla's own experiments come as data packs that replace some of these.
			String path = key.identifier().getPath();
			if (path.startsWith("chests/")) {
				String chest = path.substring("chests/".length());
				if (OLD_CHESTS.contains(chest)) {
					table.withPool(LootPool.lootPool().add(LootItem.lootTableItem(InkItems.LOOSE_LEAF)).when(LootItemRandomChanceCondition.randomChance(LEAF_CHANCE)));
				}
				if (DEADLY_CHESTS.contains(chest)) {
					table.withPool(LootPool.lootPool().add(LootItem.lootTableItem(InkItems.SCORCHED_LEAF)).when(LootItemRandomChanceCondition.randomChance(SCORCHED_CHANCE)));
				}
			}
		});
	}

	public static Set<Symbol> foundBy(Player player) {
		Set<Symbol> found = EnumSet.copyOf(FIRST);
		found.addAll(player.getAttachedOrElse(FOUND, Set.of()));
		return found;
	}

	/** The symbols of a spell that worked, whoever taught them. */
	public static void learnFrom(ServerPlayer caster, Inkwork inkwork) {
		learn(caster, Stream.concat(inkwork.hearts().stream(), inkwork.marks().stream()).map(Inkwork.Sign::symbol)
			.filter(symbol -> !Forbidden.limits(caster.level(), List.of(symbol))).toList());
		Trials.cast(caster, inkwork);
	}

	static void learn(ServerPlayer player, Collection<Symbol> symbols) {
		Set<Symbol> found = foundBy(player);
		List<Symbol> added = symbols.stream().distinct().filter(found::add).toList();
		if (added.isEmpty()) {
			return;
		}
		player.setAttached(FOUND, Set.copyOf(found));
		for (Symbol symbol : added) {
			player.sendSystemMessage(Component.translatable("inkmagic.copybook.learned", name(symbol).copy().withStyle(ChatFormatting.GOLD)));
		}
		player.level().playSound(null, player, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1, 1);
	}

	public static Component name(Symbol symbol) {
		return Component.translatable("inkmagic.symbol." + symbol.name().toLowerCase(Locale.ROOT));
	}

	/** What it does, in a line or two. */
	public static Component meaning(Symbol symbol) {
		return Component.translatable("inkmagic.symbol." + symbol.name().toLowerCase(Locale.ROOT) + ".meaning");
	}
}
