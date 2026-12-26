package com.superawesomestuff.inkmagic.surface;

import com.mojang.serialization.Codec;
import com.superawesomestuff.inkmagic.Rules;
import com.superawesomestuff.inkmagic.copybook.Copybook;
import com.superawesomestuff.inkmagic.copybook.Trials;
import com.superawesomestuff.inkmagic.reading.Dot;
import com.superawesomestuff.inkmagic.reading.Inkwork;
import com.superawesomestuff.inkmagic.reading.InkworkReader;
import com.superawesomestuff.inkmagic.reading.Ring;
import com.superawesomestuff.inkmagic.reading.Stroke;
import com.superawesomestuff.inkmagic.spell.Casting;
import com.superawesomestuff.inkmagic.spell.Forbidden;
import com.superawesomestuff.inkmagic.spell.Origin;
import com.superawesomestuff.inkmagic.spell.Spell;
import com.superawesomestuff.inkmagic.threshold.Thresholds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One drawing on the side of some blocks. It owns all its ink, however many blocks that crosses, and works each spell in it for
 * as long as that spell's ring is closed and the ink lasts.
 */
public class InkworkEntity extends Entity {
	/** From the block it was started on, in blocks. Big enough for a ring with a radius of 3. */
	private static final float FURTHEST = 7;
	private static final int TICKS_BETWEEN_CASTS = 10, CASTS_BETWEEN_SOUNDS = 6, TICKS_BETWEEN_CHECKS = 20;
	/** How often rain takes a drop's width of ink, for each check, and how wide that is in blocks. */
	private static final float RAIN = 0.25F, DROP = 0.12F;
	/** Pieces of one line start this close to where the last one ended, in blocks. */
	private static final float JOINED = 0.03F;
	private static final EntityDataAccessor<Integer> GLOW = SynchedEntityData.defineId(InkworkEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Byte> FADED = SynchedEntityData.defineId(InkworkEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Boolean> WAXED = SynchedEntityData.defineId(InkworkEntity.class, EntityDataSerializers.BOOLEAN);

	/** The drawings that could work, by who drew them, and when each last asked. In the order that they started. Only used on the server thread. */
	static final Map<UUID, Map<InkworkEntity, Long>> WORKING = new HashMap<>();

	private record Working(Inkwork inkwork, Spell spell) {
	}

	private Surface surface = new Surface(BlockPos.ZERO, Direction.UP);
	private List<Stroke> strokes = List.of();
	private @Nullable UUID scribe;
	/** How much of the ink is used up, from 0 to 1. Only working wears it. */
	private float worn;
	private List<Working> spells = List.of();
	/** Not before this game time, however often the ring opens and closes meanwhile. */
	private long nextCast;
	private int casts;
	/** Its scribe has been told that too many of their drawings are at work. */
	private boolean refused;
	/** Whether its scribe has just drawn, and wants to know what is wrong with it. */
	private boolean asked;
	/** Whether {@link #spells} is what the ink says now. */
	private boolean understood;
	/** The thresholds in it that wait, as far as the world knows. Null until it has been told. */
	private @Nullable List<Thresholds.Ring> thresholds;
	/** The ink has changed since players were last sent it, and since it was last read. */
	private boolean unsent = true, unread = true;

	public InkworkEntity(EntityType<? extends InkworkEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	static InkworkEntity start(ServerLevel level, Surface surface, Stroke stroke, ServerPlayer scribe) {
		InkworkEntity inkwork = new InkworkEntity(Surfaces.INKWORK, level);
		inkwork.surface = surface;
		inkwork.scribe = scribe.getUUID();
		inkwork.asked = true;
		inkwork.strokes = List.of(stroke);
		inkwork.setPos(surface.toWorld(new Dot(0.5F, 0.5F)));
		return inkwork;
	}

	public Surface surface() {
		return this.surface;
	}

	public List<Stroke> strokes() {
		return this.strokes;
	}

	/** The colour of the light it gives off, or 0 while no spell in it works. */
	public int glow() {
		return this.entityData.get(GLOW);
	}

	/** From 0 for fresh ink to 1. */
	public float faded() {
		return this.entityData.get(FADED) / 100F;
	}

	public boolean isWaxed() {
		return this.entityData.get(WAXED);
	}

	void wax() {
		this.entityData.set(WAXED, true);
	}

	/** On the client, when the server sends it. */
	public void show(Surface surface, List<Stroke> strokes) {
		this.surface = surface;
		this.setStrokes(strokes);
	}

	/** Whether a line on a surface level with this one touches the box around the ink, or comes this close to it. */
	boolean isNear(Surface surface, Stroke stroke, float distance) {
		AABB box = this.getBoundingBox().inflate(distance);
		return stroke.dots().stream().anyMatch(dot -> box.contains(surface.toWorld(dot))) || box.intersects(box(surface, List.of(stroke)));
	}

	/** Whether all of these stays close enough to where the first drawing started to be one. */
	static boolean isWithin(List<InkworkEntity> joined, Surface surface, Stroke stroke) {
		return together(joined, surface, stroke).stream().flatMap(ink -> ink.dots().stream()).allMatch(dot -> Math.abs(dot.x()) < FURTHEST && Math.abs(dot.y()) < FURTHEST);
	}

	/** Whether these drawings and a line are little enough ink for one. */
	static boolean canHold(List<InkworkEntity> joined, Surface surface, Stroke stroke) {
		List<Stroke> all = together(joined, surface, stroke);
		return all.size() <= InkworkReader.MOST_STROKES_READ && InkStrokes.dots(all) <= InkworkReader.MOST_DOTS_READ;
	}

	private static List<Stroke> together(List<InkworkEntity> joined, Surface surface, Stroke stroke) {
		Surface into = joined.isEmpty() ? surface : joined.getFirst().surface;
		List<Stroke> all = new ArrayList<>(List.of(moved(stroke, surface, into)));
		joined.forEach(inkwork -> inkwork.strokes.forEach(ink -> all.add(moved(ink, inkwork.surface, into))));
		return all;
	}

	/**
	 * Adds a line, and any other drawings that it joins to this one. Whoever draws last answers for the spell, because the last
	 * line is the one that sets it off.
	 */
	void draw(Surface surface, Stroke stroke, boolean continues, List<InkworkEntity> others, ServerPlayer scribe) {
		List<Stroke> strokes = new ArrayList<>(this.strokes);
		float used = this.worn * InkStrokes.length(this.strokes);
		boolean waxed = this.isWaxed();
		for (InkworkEntity other : others) {
			other.strokes.forEach(ink -> strokes.add(moved(ink, other.surface, this.surface)));
			used += other.worn * InkStrokes.length(other.strokes);
			waxed &= other.isWaxed();
			other.discard();
		}
		Stroke here = moved(stroke, surface, this.surface);
		Optional<Stroke> before = strokes.stream().filter(ink -> continues && ink.dots().getLast().distanceTo(here.dots().getFirst()) < JOINED).findFirst();
		if (before.isPresent()) {
			List<Dot> dots = new ArrayList<>(before.get().dots());
			dots.addAll(here.dots().subList(1, here.dots().size()));
			strokes.set(strokes.indexOf(before.get()), new Stroke(dots));
		} else {
			strokes.add(here);
		}
		// Fresh ink only makes up for its own share, so mending a small gap doesn't renew the whole drawing.
		this.setWorn(used / InkStrokes.length(strokes));
		this.entityData.set(WAXED, waxed);
		this.scribe = scribe.getUUID();
		this.asked = true;
		this.setStrokes(strokes);
	}

	/** Takes away the ink this close to a line, and leaves the rest of each stroke. */
	void rub(Surface surface, Stroke along, float distance) {
		Stroke here = moved(along, surface, this.surface);
		float left = Float.MAX_VALUE, top = Float.MAX_VALUE, right = -Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
		for (Dot dot : here.dots()) {
			left = Math.min(left, dot.x() - distance);
			right = Math.max(right, dot.x() + distance);
			top = Math.min(top, dot.y() - distance);
			bottom = Math.max(bottom, dot.y() + distance);
		}
		float l = left, t = top, r = right, b = bottom;
		this.keepOnly(dot -> dot.x() < l || dot.x() > r || dot.y() < t || dot.y() > b || here.dots().stream().allMatch(rubbed -> rubbed.distanceTo(dot) > distance));
	}

	private static Stroke moved(Stroke stroke, Surface from, Surface to) {
		return from.equals(to) ? stroke : new Stroke(stroke.dots().stream().map(dot -> to.toDot(from.toWorld(dot))).toList());
	}

	private void keepOnly(Predicate<Dot> keep) {
		List<Stroke> left = new ArrayList<>();
		for (Stroke stroke : this.strokes) {
			List<Dot> piece = new ArrayList<>();
			for (Dot dot : stroke.dots()) {
				if (keep.test(dot)) {
					piece.add(dot);
				} else {
					addPiece(left, piece);
					piece = new ArrayList<>();
				}
			}
			addPiece(left, piece);
		}
		if (!left.equals(this.strokes)) {
			// Pieces can outnumber what a drawing may hold. The shortest are the ones nobody will miss.
			left.sort((a, b) -> Float.compare(b.length(), a.length()));
			this.setStrokes(left.subList(0, Math.min(left.size(), InkworkReader.MOST_STROKES_READ)));
		}
	}

	private static void addPiece(List<Stroke> strokes, List<Dot> piece) {
		if (piece.size() > 1) {
			strokes.add(new Stroke(piece));
		}
	}

	private void setStrokes(List<Stroke> strokes) {
		this.strokes = List.copyOf(strokes);
		this.unsent = this.unread = true;
		this.understood = false;
		this.setPos(this.position());
	}

	private void setWorn(float worn) {
		this.worn = worn;
		this.entityData.set(FADED, (byte) (worn * 100));
	}

	ShowInkwork packet() {
		return new ShowInkwork(this.getId(), this.surface, this.strokes);
	}

	@Override
	public void tick() {
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}
		if ((level.getGameTime() + this.getId()) % TICKS_BETWEEN_CHECKS == 0) {
			this.weather(level);
		}
		if (this.strokes.isEmpty() || Thresholds.isBurnt(level, this.getUUID())) {
			this.discard();
			return;
		}
		if (this.unsent) {
			this.unsent = false;
			ShowInkwork packet = this.packet();
			for (ServerPlayer player : PlayerLookup.tracking(this)) {
				ServerPlayNetworking.send(player, packet);
			}
		}
		if (this.unread) {
			// What the old ink said no longer counts, even while the new ink is being read.
			this.unread = false;
			this.spells = List.of();
			Readings.ask(this, level.getServer());
		}
		this.work(level);
	}

	/** What the ink said when it was read. It may have changed since, and then it's read again. */
	void understand(List<Stroke> read, List<Inkwork> inkworks) {
		if (read == this.strokes) {
			ServerPlayer player = this.asked && this.level() instanceof ServerLevel level && this.scribe != null ? level.getServer().getPlayerList().getPlayer(this.scribe) : null;
			this.asked = false;
			this.understood = true;
			if (player != null && inkworks.stream().anyMatch(inkwork -> inkwork.closed() && inkwork.unreadable())) {
				player.sendOverlayMessage(Component.translatable("inkmagic.unreadable"));
			}
			if (player != null && inkworks.stream().anyMatch(inkwork -> inkwork.closed() && Forbidden.limits(player.level(), inkwork.hearts().stream().map(Inkwork.Sign::symbol).toList()))) {
				player.sendOverlayMessage(Forbidden.refusal());
			}
			this.spells = inkworks.stream().filter(inkwork -> !inkwork.unreadable()).map(inkwork -> new Working(inkwork, Spell.of(inkwork, inkwork.radius()))).toList();
		}
	}

	private void work(ServerLevel level) {
		List<Working> closed = this.spells.stream().filter(spell -> spell.inkwork.rings().stream().allMatch(ring -> this.isClosed(level, ring)) && !Forbidden.refuses(level, spell.spell.hearts())).toList();
		if (!this.takesATurn(level, !closed.isEmpty())) {
			closed = List.of();
		}
		// While it's being read, it's still taken to say what it said before. Otherwise a ring would be forgotten each time it loads.
		List<Thresholds.Ring> waiting = closed.stream().filter(spell -> this.scribe != null && Thresholds.leads(level, spell.inkwork))
			.map(spell -> Thresholds.ring(this.getUUID(), this.scribe, spell.inkwork, this.surface.toWorld(spell.inkwork.ring().centre()), this.surface.out())).toList();
		if (this.understood && !waiting.equals(this.thresholds)) {
			this.thresholds = waiting;
			Thresholds.open(level, this.getUUID(), waiting);
		}
		this.entityData.set(GLOW, closed.stream().mapToInt(spell -> spell.spell.colour()).filter(colour -> colour != 0).findFirst().orElse(0));
		if (closed.isEmpty() || level.getGameTime() < this.nextCast) {
			return;
		}
		this.nextCast = level.getGameTime() + TICKS_BETWEEN_CASTS;
		for (Working spell : closed) {
			Origin origin = this.origin(level, spell.inkwork.ring());
			Casting.cast(spell.spell, origin, this.casts % CASTS_BETWEEN_SOUNDS == 0 && !Thresholds.onlyWaits(spell.spell.hearts()));
			if (origin.caster() != null) {
				Copybook.learnFrom(origin.caster(), spell.inkwork);
				Trials.worked(origin.caster(), spell.inkwork, origin.at());
			}
		}
		for (Thresholds.Ring ring : waiting) {
			Origin origin = this.origin(level, closed.getFirst().inkwork.ring());
			if (origin.caster() != null && !this.isRemoved()) {
				Thresholds.work(ring, origin);
			}
		}
		if (this.isRemoved()) {
			return; // Someone went through, and it burnt.
		}
		this.casts++;
		this.setWorn(this.worn + (float) closed.stream().filter(spell -> !Thresholds.onlyWaits(spell.spell.hearts())).mapToDouble(spell -> TICKS_BETWEEN_CASTS / (20 * spell.spell.seconds())).max().orElse(0));
		if (this.worn >= 1) {
			this.discard();
			return;
		}
		for (Working spell : closed) {
			if (spell.spell.hearts().isEmpty()) {
				// An empty ring lets go at once and takes its ink with it.
				this.keepOnly(dot -> spell.inkwork.rings().stream().allMatch(ring -> dot.distanceTo(ring.centre()) > ring.radius() * 1.2F));
			}
		}
	}

	/** Whether its scribe may have this one working too. The ones that started first go on, and the rest wait their turn. */
	private boolean takesATurn(ServerLevel level, boolean closed) {
		Map<InkworkEntity, Long> working = WORKING.computeIfAbsent(this.scribe, any -> new LinkedHashMap<>());
		if (!closed) {
			working.remove(this);
			this.refused = false;
			return false;
		}
		// Whatever stopped asking is gone, has another scribe now, or is too far away to work.
		working.values().removeIf(asked -> level.getGameTime() - asked > TICKS_BETWEEN_CHECKS);
		working.put(this, level.getGameTime());
		if (working.keySet().stream().limit(level.getGameRules().get(Rules.WORKING_DRAWINGS)).anyMatch(first -> first == this)) {
			this.refused = false;
			return true;
		}
		if (!this.refused && this.scribe != null && level.getServer().getPlayerList().getPlayer(this.scribe) instanceof ServerPlayer player) {
			player.sendOverlayMessage(Component.translatable("inkmagic.surface.too_many"));
		}
		this.refused = true;
		return false;
	}

	/** A powered block under the gap carries the ring across it. */
	private boolean isClosed(ServerLevel level, Ring ring) {
		return ring.closed() || level.hasNeighborSignal(this.surface.under(
			new Dot(ring.centre().x() + ring.radius() * (float) Math.cos(ring.gapAt()), ring.centre().y() + ring.radius() * (float) Math.sin(ring.gapAt()))));
	}

	private Origin origin(ServerLevel level, Ring ring) {
		ServerPlayer caster = this.scribe == null ? null : level.getServer().getPlayerList().getPlayer(this.scribe);
		// Someone in another world can't answer for what happens here.
		return new Origin(level, caster != null && caster.level() == level ? caster : null, this.surface.toWorld(ring.centre()),
			this.surface.out(), this.surface.right(), this.surface.down(), false);
	}

	/** Ink goes with the block it's on, and with water unless it's waxed. Blocks that aren't loaded are taken to be there. */
	private void weather(ServerLevel level) {
		Map<BlockPos, Boolean> held = new HashMap<>();
		this.keepOnly(dot -> held.computeIfAbsent(this.surface.under(dot), under -> !level.isLoaded(under)
			|| Surfaces.holdsInk(level, under, this.surface.face()) && (this.isWaxed() || level.getFluidState(under.relative(this.surface.face())).isEmpty())));
		if (!this.isWaxed() && !this.strokes.isEmpty() && this.random.nextFloat() < RAIN) {
			List<Dot> dots = Util.getRandom(this.strokes, this.random).dots();
			Dot drop = Util.getRandom(dots, this.random);
			if (level.isRainingAt(this.surface.under(drop).relative(this.surface.face()))) {
				this.rub(this.surface, new Stroke(List.of(drop)), DROP);
			}
		}
	}

	@Override
	public void onRemoval(RemovalReason reason) {
		super.onRemoval(reason);
		if (reason.shouldDestroy() && this.level() instanceof ServerLevel level) {
			Thresholds.open(level, this.getUUID(), List.of());
		}
	}

	private static AABB box(Surface surface, List<Stroke> strokes) {
		Vec3 low = null, high = null;
		for (Stroke stroke : strokes) {
			for (Dot dot : stroke.dots()) {
				Vec3 at = surface.toWorld(dot);
				low = low == null ? at : new Vec3(Math.min(low.x, at.x), Math.min(low.y, at.y), Math.min(low.z, at.z));
				high = high == null ? at : new Vec3(Math.max(high.x, at.x), Math.max(high.y, at.y), Math.max(high.z, at.z));
			}
		}
		return new AABB(low, high).inflate(0.02);
	}

	@Override
	protected AABB makeBoundingBox(Vec3 position) {
		// Called by the parent's constructor, before there are strokes.
		return this.strokes == null || this.strokes.isEmpty() ? super.makeBoundingBox(position) : box(this.surface, this.strokes);
	}

	/** In front of the ink. Its own place is on the edge of the block, which is dark inside. */
	@Override
	public Vec3 getLightProbePosition(float partialTick) {
		return Vec3.atCenterOf(this.surface.origin().relative(this.surface.face()));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		data.define(GLOW, 0);
		data.define(FADED, (byte) 0);
		data.define(WAXED, false);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		this.surface = in.read("surface", Surface.CODEC).orElse(this.surface);
		this.scribe = in.read("scribe", UUIDUtil.CODEC).orElse(null);
		this.setWorn(in.read("worn", Codec.floatRange(0, 1)).orElse(0F));
		this.entityData.set(WAXED, in.read("waxed", Codec.BOOL).orElse(false));
		this.setStrokes(in.read("strokes", InkStrokes.CODEC).orElse(List.of()));
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		out.store("version", Codec.INT, InkworkReader.VERSION);
		out.store("surface", Surface.CODEC, this.surface);
		out.store("strokes", InkStrokes.CODEC, this.strokes);
		out.storeNullable("scribe", UUIDUtil.CODEC, this.scribe);
		out.store("worn", Codec.FLOAT, this.worn);
		out.store("waxed", Codec.BOOL, this.isWaxed());
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	/** Its box covers all its ink, so it would hold down any pressure plate inside. */
	@Override
	public boolean isIgnoringBlockTriggers() {
		return true;
	}

	@Override
	public boolean ignoreExplosion(Explosion explosion) {
		return true;
	}

	@Override
	public void push(double x, double y, double z) {
	}

	@Override
	protected boolean repositionEntityAfterLoad() {
		return false;
	}
}
