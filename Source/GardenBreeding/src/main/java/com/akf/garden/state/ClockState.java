package com.akf.garden.state;

import com.akf.garden.AkGarden;
import com.mojang.serialization.Codec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** 花の時刻のもと（SavedData {@code ak_garden:clock}、設計書 5.1.6・10章）：ベッドで飛ばした時間の累計（ティック）。 */
public final class ClockState extends SavedData {
	public static final Codec<ClockState> CODEC = Codec.LONG.fieldOf("skipped").orElse(0L).codec().xmap(ClockState::new, s -> s.skipped);

	public static final SavedDataType<ClockState> TYPE = new SavedDataType<>(AkGarden.id("clock"), ClockState::new, CODEC, null);

	private long skipped;

	private ClockState() {
	}

	private ClockState(long skipped) {
		this.skipped = Math.max(0, skipped);
	}

	public static ClockState get(MinecraftServer server) {
		return server.getDataStorage().computeIfAbsent(TYPE);
	}

	/** ベッドで飛ばした時間の累計（ティック）。 */
	public long skipped() {
		return skipped;
	}

	/** 飛ばした時間を足す。 */
	public void addSkipped(long ticks) {
		if (ticks <= 0) return;
		skipped += ticks;
		setDirty();
	}
}
