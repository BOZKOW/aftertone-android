package io.github.bozkow.vibevisualizer.lyrics

/** Collapsing dot space and portrait scrolling must cancel with the same easing; retain PiP’s existing motion. */
internal fun breakGeometryEase(inPip: Boolean): (Double) -> Double = if (inPip) Ease.ease else Ease.eOut
