package com.superawesomestuff.inkmagic.mixin;

import com.superawesomestuff.inkmagic.InkItems;
import com.superawesomestuff.inkmagic.charm.Charm;
import com.superawesomestuff.inkmagic.page.DrawingTooltip;
import com.superawesomestuff.inkmagic.page.PageDrawing;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Any item can be a charm, so the picture can't come from our own items. */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
	@Inject(method = "getTooltipImage", at = @At("RETURN"), cancellable = true)
	private void inkmagic$showDrawing(CallbackInfoReturnable<Optional<TooltipComponent>> image) {
		ItemStack stack = (ItemStack) (Object) this;
		Charm charm = stack.get(InkItems.CHARM);
		PageDrawing drawing = charm == null ? stack.get(InkItems.DRAWING) : charm.drawing();
		TooltipDisplay display = stack.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT);
		if (drawing != null && display.shows(charm == null ? InkItems.DRAWING : InkItems.CHARM) && image.getReturnValue().isEmpty()) {
			image.setReturnValue(Optional.of(new DrawingTooltip(drawing)));
		}
	}
}
