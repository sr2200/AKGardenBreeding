package com.akf.garden.network;

import com.akf.garden.AkGarden;
import com.akf.garden.component.GoalData;
import com.akf.garden.core.goal.Goal;
import com.akf.garden.item.GoalTagItem;
import com.akf.garden.registry.ModDataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * 目標の札に書く（設計書 4.9）：クライアントの書く画面から送り、サーバーが手に持った札に書く。
 *
 * @param offhand 札をもう片方の手に持っている
 * @param goal    書いた目標（何も書いていなければ {@link Goal#ANY}）
 */
public record GoalWriteC2S(boolean offhand, Goal goal) implements CustomPacketPayload {
	public static final Type<GoalWriteC2S> TYPE = new Type<>(AkGarden.id("goal_write"));
	public static final StreamCodec<RegistryFriendlyByteBuf, GoalWriteC2S> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, GoalWriteC2S::offhand,
			GoalData.STREAM_CODEC, GoalWriteC2S::goal,
			GoalWriteC2S::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	/** サーバーで受け取った時：手の札に書く。札を持っていなければ何もしない。 */
	public void handle(ServerPlayer player) {
		ItemStack stack = player.getItemInHand(offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
		if (!(stack.getItem() instanceof GoalTagItem)) return;
		if (goal == null || goal.isEmpty()) stack.remove(ModDataComponents.GOAL);
		else stack.set(ModDataComponents.GOAL, goal);
	}
}
