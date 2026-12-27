package solartagger.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import solartagger.SolarTagger;

@Mixin(Display.TextDisplay.class)
public class HologramMixin {
    @Inject(method = "getText", at = @At("RETURN"), cancellable = true, require = 0)
    private void solartagger$hologram(CallbackInfoReturnable<Component> cir) {
        cir.setReturnValue(SolarTagger.tagText(cir.getReturnValue()));
    }
}
