package com.superawesomestuff.inkmagic.page;

import com.superawesomestuff.inkmagic.Inkmagic;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Inkwork;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.spell.Forbidden;
import com.superawesomestuff.inkmagic.spell.Origin;
import com.superawesomestuff.inkmagic.spell.Spell;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Lights up a drawing in the air for a moment, where a page or a charm casts it.
 *
 * @param at the middle of the page
 * @param out away from the drawing
 * @param right towards the right of the drawing
 * @param down towards the bottom of the drawing
 * @param size 1 is as big as a page
 */
public record Flare(PageDrawing drawing, Vec3 at, Vec3 out, Vec3 right, Vec3 down, float size, int colour) implements CustomPacketPayload {
	public static final Type<Flare> TYPE = new Type<>(Inkmagic.id("flare"));
	public static final StreamCodec<RegistryFriendlyByteBuf, Flare> CODEC = StreamCodec.composite(
		PageDrawing.STREAM_CODEC, Flare::drawing, Vec3.STREAM_CODEC, Flare::at, Vec3.STREAM_CODEC, Flare::out, Vec3.STREAM_CODEC, Flare::right, Vec3.STREAM_CODEC, Flare::down, ByteBufCodecs.FLOAT, Flare::size, ByteBufCodecs.INT, Flare::colour, Flare::new);
	private static final double SEEN_FROM = 48;
	/** Enough for something seen for half a second, because boots can cast four times a second. */
	private static final int MOST_DOTS = 600;
	private static final int PLAIN = 0xE8E4FF;

	/**
	 * Shows a drawing to everyone near.
	 *
	 * @param size 1 is as big as a page
	 */
	public static void show(PageDrawing drawing, List<Inkwork> inkworks, Origin origin, float size) {
		int colour = inkworks.stream().filter(inkwork -> !inkwork.unreadable()).map(inkwork -> Spell.of(inkwork, 1))
			.filter(spell -> !Forbidden.refuses(origin.level(), spell.hearts())).mapToInt(Spell::colour).filter(any -> any != 0).findFirst().orElse(PLAIN);
		Flare flare = new Flare(thinned(drawing), origin.at(), origin.out(), origin.right(), origin.down(), size, colour);
		PlayerLookup.around(origin.level(), origin.at(), SEEN_FROM).forEach(player -> ServerPlayNetworking.send(player, flare));
	}

	private static PageDrawing thinned(PageDrawing drawing) {
		int every = 1 + drawing.dots() / MOST_DOTS;
		List<Stroke> strokes = new ArrayList<>();
		for (Stroke stroke : drawing.strokes()) {
			List<Dot> dots = new ArrayList<>();
			for (int i = 0; i < stroke.dots().size(); i++) {
				if (i % every == 0 || i == stroke.dots().size() - 1) {
					dots.add(stroke.dots().get(i));
				}
			}
			strokes.add(new Stroke(dots));
		}
		return new PageDrawing(drawing.version(), strokes);
	}

	@Override
	public Type<Flare> type() {
		return TYPE;
	}
}
