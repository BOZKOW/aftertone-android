package io.github.bozkow.vibevisualizer.core
import org.junit.Assert.*
import org.junit.Test
class BoundedInputTest {
    @Test fun exactLimitAndShortStreamsRemainIntact() {
        assertArrayEquals(byteArrayOf(1,2,3),byteArrayOf(1,2,3).inputStream().readBounded(3))
        assertArrayEquals(byteArrayOf(1,2),byteArrayOf(1,2).inputStream().readBounded(3))
    }
    @Test(expected=java.io.IOException::class) fun extraBytesAreRejectedInsteadOfTruncatedOrReadUnbounded() {
        byteArrayOf(1,2,3,4).inputStream().readBounded(3)
    }
}
