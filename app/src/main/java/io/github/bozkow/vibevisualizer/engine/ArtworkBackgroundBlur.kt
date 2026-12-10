package io.github.bozkow.vibevisualizer.engine

/** Shared Settings → Blur strength, expressed in the background layer's pixel coordinates. */
internal fun artworkBackgroundBlur(amount: Int, extent: Float = 128f): Float {
    val percent=amount.coerceIn(0,100)
    return if(percent==0) 0f else (2f+percent/60f*6f)*(extent/128f)
}

/** Match the variance of CoverColors' three box passes, including fractional-radius blending.
 * Android's blur radius maps to sigma as radius*.57735+.5. The warped output is magnified
 * by 1/warpScale, so blurring it afterward must account for that magnification too. */
internal fun artworkBackgroundGaussianBlur(amount: Int, extent: Float = 320f, warpScale: Float = 1f): Float {
    val radius=artworkBackgroundBlur(amount)
    if(radius == 0f) return 0f
    val lo=kotlin.math.floor(radius)
    val fraction=radius-lo
    val variance=lo*(lo+1f)*(1f-fraction)+(lo+1f)*(lo+2f)*fraction
    val sigma=kotlin.math.sqrt(variance)*(extent/128f)/warpScale
    return ((sigma-.5f)/.57735f).coerceAtLeast(0f)
}
