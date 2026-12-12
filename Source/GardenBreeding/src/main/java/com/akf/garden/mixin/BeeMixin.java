package com.akf.garden.mixin;

import com.akf.garden.breeding.BeePollination;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ミツバチの受粉（設計書 5.9）：品種の花は咲いている時だけミツバチを呼び（タグには入れない）、蜜を集め終えた時に花粉を運ぶ。
 */
@Mixin(Bee.class)
public abstract class BeeMixin {
	@Inject(method = "attractsBees", at = @At("HEAD"), cancellable = true)
	private static void akGarden$attractsBees(BlockState state, CallbackInfoReturnable<Boolean> cir) {
		Boolean attracts = BeePollination.attracts(state);
		if (attracts != null) cir.setReturnValue(attracts);
	}

	@Inject(method = "setHasNectar", at = @At("HEAD"))
	private void akGarden$onNectar(boolean hasNectar, CallbackInfo ci) {
		Bee bee = (Bee) (Object) this;
		if (hasNectar && !bee.hasNectar() && bee.level() instanceof ServerLevel level) {
			BeePollination.onNectar(level, bee, bee.getSavedFlowerPos());
		}
	}
}
