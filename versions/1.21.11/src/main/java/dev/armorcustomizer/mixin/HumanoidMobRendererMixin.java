package dev.armorcustomizer.mixin;

import dev.armorcustomizer.render.StyleManager;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks the point where vanilla copies a humanoid's equipment into its per-frame render state.
 * Signature verified against 1.21.11:
 *   static void extractHumanoidRenderState(LivingEntity, HumanoidRenderState, float, ItemModelResolver)
 */
@Mixin(HumanoidMobRenderer.class)
public abstract class HumanoidMobRendererMixin {
    @Inject(method = "extractHumanoidRenderState", at = @At("TAIL"))
    private static void armorcustomizer$restyle(LivingEntity entity, HumanoidRenderState state,
                                                float partialTick, ItemModelResolver resolver, CallbackInfo ci) {
        StyleManager.applyToRenderState(entity, state);
    }
}
