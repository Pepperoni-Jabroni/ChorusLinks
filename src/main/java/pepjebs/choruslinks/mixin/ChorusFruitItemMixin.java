package pepjebs.choruslinks.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.consume_effects.TeleportRandomlyConsumeEffect;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pepjebs.choruslinks.utils.ChorusLinksUtils;

@Mixin(TeleportRandomlyConsumeEffect.class)
public class ChorusFruitItemMixin {

    @Inject(method = "apply", at = @At("HEAD"), cancellable = true)
    private void onFinishUsingDoChorusLinkSearch(
            Level level,
            ItemStack stack,
            LivingEntity user,
            CallbackInfoReturnable<Boolean> cir) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (!(user instanceof ServerPlayer serverPlayer)) return;
        BlockPos targetChorusLink = ChorusLinksUtils.doChorusLinkSearch(stack, serverLevel, serverPlayer);
        if (targetChorusLink != null) {
            ChorusLinksUtils.doChorusLinkTeleport(stack, serverLevel, serverPlayer, targetChorusLink);
            cir.setReturnValue(true);
        }
    }
}
