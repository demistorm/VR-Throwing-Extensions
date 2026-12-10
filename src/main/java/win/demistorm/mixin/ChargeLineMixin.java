package win.demistorm.mixin;

//? if >=1.21.1 && <26.4
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import win.demistorm.client.ChargeLineRenderer;

//? if >=26.4 {
/*@Mixin(net.minecraft.client.gui.Hud.class)
public abstract class ChargeLineMixin {

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void vr_throwing_extensions$chargeLine(GuiGraphics graphics, CallbackInfo ci) {
        ChargeLineRenderer.render(graphics);
    }
}
*///?} else if >=26.2 {
/*@Mixin(net.minecraft.client.gui.Hud.class)
public abstract class ChargeLineMixin {

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void vr_throwing_extensions$chargeLine(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        ChargeLineRenderer.render(graphics);
    }
}
*///?} else if <=1.20.1 {
/*@Mixin(net.minecraft.client.gui.Gui.class)
public abstract class ChargeLineMixin {

    @Inject(method = "render", at = @At("RETURN"))
    private void vr_throwing_extensions$chargeLine(GuiGraphics graphics, float partialTick, CallbackInfo ci) {
        ChargeLineRenderer.render(graphics);
    }
}
*///?} else {
@Mixin(net.minecraft.client.gui.Gui.class)
public abstract class ChargeLineMixin {

    @Inject(method = "render", at = @At("RETURN"))
    private void vr_throwing_extensions$chargeLine(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        ChargeLineRenderer.render(graphics);
    }
}
//?}
