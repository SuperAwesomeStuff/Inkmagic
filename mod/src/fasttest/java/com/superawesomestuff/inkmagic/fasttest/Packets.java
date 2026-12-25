package com.superawesomestuff.inkmagic.fasttest;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.impl.client.gametest.threading.ThreadingImpl;

/** Counts the packets on their way between the client and the server, which run in the same process. */
public final class Packets {
	private static final AtomicInteger ON_THEIR_WAY = new AtomicInteger();

	private Packets() {
	}

	public static void sent() {
		ON_THEIR_WAY.incrementAndGet();
	}

	public static void received() {
		ON_THEIR_WAY.decrementAndGet();
	}

	/** What was still on its way to or from a closed connection never arrives. */
	public static void connectionClosed() {
		ON_THEIR_WAY.set(0);
	}

	/**
	 * The client handles the server's packets once per tick. In real time the server has finished its tick long before that.
	 * Here both tick at once, so the client has to wait for it.
	 */
	public static void waitForServerTick() {
		waitUntil(() -> ThreadingImpl.PHASER.getUnarrivedParties() <= 1 && ON_THEIR_WAY.get() <= 0);
	}

	public static void waitForDelivery() {
		waitUntil(() -> ON_THEIR_WAY.get() <= 0);
	}

	/** Gives up after a normal tick's length. */
	private static void waitUntil(BooleanSupplier done) {
		long start = System.nanoTime();
		while (!done.getAsBoolean() && System.nanoTime() - start < FastTests.NORMAL_TICK_NANOS) {
			LockSupport.parkNanos(20_000);
		}
	}
}
