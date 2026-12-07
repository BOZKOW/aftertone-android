package io.github.bozkow.vibevisualizer.lyrics
import org.junit.Assert.*
import org.junit.Test
class BreakGeometryTest {
    @Test fun collapsingDotsCannotMakeTheNewLineDipThenJumpBackUp() {
        val dots = Tween(133f); dots.set(0f,0.0,550.0,breakGeometryEase(false))
        val scroll = Tween(-133f); scroll.set(0f,0.0,550.0,Ease.eOut)
        for (frame in 0..70) assertEquals(0f,dots.value(frame*8.0)+scroll.value(frame*8.0),.001f)
    }
    @Test fun pipRetainsItsOriginalCompensationCurve() {
        for (x in listOf(0.0,.2,.5,.8,1.0)) assertEquals(Ease.ease(x),breakGeometryEase(true)(x),0.0)
    }
}
