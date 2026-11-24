package com.akf.garden.client;

import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.block.BreedFlowerBlockEntity;
import com.akf.garden.breeding.Pollination;
import com.akf.garden.component.PollenData;
import com.akf.garden.item.FlowerText;
import com.akf.garden.registry.ModDataComponents;
import com.akf.garden.registry.ModItems;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * 受粉の筆で花粉を取ったあと、別の花を見ると「血の近さ 50%（近い）」を画面の下に出す（設計書 4.7.2・5.5）。
 * 花の遺伝子（株の番号と先祖）は、着色のためにクライアントにも届いているので、ここで計算する（表示だけ）。
 */
public final class BrushKinshipHint {
	/** 同じ花を見続けている時に、出し直す間隔（ティック）。 */
	private static final int REPEAT_TICKS = 40;

	private static BlockPos lastPos;
	private static int sinceShown;

	private BrushKinshipHint() {
	}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(BrushKinshipHint::tick);
	}

	private static void tick(Minecraft client) {
		if (client.player == null || client.level == null) return;
		PollenData pollen = heldPollen(client);
		HitResult hit = client.hitResult;
		if (pollen == null || !(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
			lastPos = null;
			return;
		}
		BlockPos pos = blockHit.getBlockPos();
		if (!(client.level.getBlockState(pos).getBlock() instanceof BreedFlowerBlock block)
				|| !(client.level.getBlockEntity(pos) instanceof BreedFlowerBlockEntity flower) || flower.genome() == null) {
			lastPos = null;
			return;
		}
		sinceShown++;
		if (pos.equals(lastPos) && sinceShown < REPEAT_TICKS) return;
		lastPos = pos.immutable();
		sinceShown = 0;
		Component message = block.strainId().equals(pollen.strain())
				? FlowerText.kinship(Pollination.kinship(pollen.father(), flower.genome()))
				: Component.translatable("message.ak_garden.other_strain");
		client.player.sendOverlayMessage(message);
	}

	private static PollenData heldPollen(Minecraft client) {
		for (InteractionHand hand : InteractionHand.values()) {
			ItemStack stack = client.player.getItemInHand(hand);
			if (stack.is(ModItems.POLLINATOR_BRUSH)) {
				PollenData pollen = stack.get(ModDataComponents.POLLEN);
				if (pollen != null) return pollen;
			}
		}
		return null;
	}
}
