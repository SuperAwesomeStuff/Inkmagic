package com.superawesomestuff.inkmagic.page;

import net.minecraft.world.inventory.tooltip.TooltipComponent;

/** A picture of what's drawn on a page or a charm. */
public record DrawingTooltip(PageDrawing drawing) implements TooltipComponent {
}
