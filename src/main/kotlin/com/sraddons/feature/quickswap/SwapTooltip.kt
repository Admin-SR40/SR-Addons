package com.sraddons.feature.quickswap

import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner
import org.joml.Vector2i
import org.joml.Vector2ic
import kotlin.math.abs

internal interface SwapTooltipHost {
    fun sraddonsAvoidSlot(bounds: ScreenRectangle)
}

private const val BORDER = 4
private const val GAP = BORDER + 1

/** Vanilla supplies the final size, including images and lines added by other mods. */
internal class SwapTooltip(
    private val delegate: ClientTooltipPositioner,
    private val slots: List<ScreenRectangle>,
) : ClientTooltipPositioner {
    override fun positionTooltip(
        screenWidth: Int,
        screenHeight: Int,
        mouseX: Int,
        mouseY: Int,
        width: Int,
        height: Int,
    ): Vector2ic {
        val original = delegate.positionTooltip(screenWidth, screenHeight, mouseX, mouseY, width, height)
        if (slots.none { it.containsPoint(mouseX, mouseY) }) return original
        val x = original.x()
        val y = original.y()
        val box = ScreenRectangle(x - BORDER, y - BORDER, width + 2 * BORDER, height + 2 * BORDER)
        if (slots.none { it.intersects(box) }) return original

        // Prefer sliding sideways so long, scrollable tooltips keep their vertical offset.
        val left = slots.minOf { it.left() } - GAP - width
        val right = slots.maxOf { it.right() } + GAP
        val fitsRight = right + width + BORDER <= screenWidth
        if (left >= BORDER && (!fitsRight || abs(left - x) < abs(right - x))) return Vector2i(left, y)
        if (fitsRight) return Vector2i(right, y)

        val above = slots.minOf { it.top() } - GAP - height
        val below = slots.maxOf { it.bottom() } + GAP
        if (above >= BORDER) return Vector2i(x, above)
        if (below + height + BORDER <= screenHeight) return Vector2i(x, below)
        return original
    }
}
