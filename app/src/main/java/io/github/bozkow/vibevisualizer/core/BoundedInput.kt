package io.github.bozkow.vibevisualizer.core

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/** Bounded reads compatible with Android 12; InputStream.readNBytes is Android 13+. */
internal fun InputStream.readBounded(limit: Int): ByteArray {
    require(limit > 0)
    val out=ByteArrayOutputStream(minOf(limit,8192))
    val buffer=ByteArray(minOf(limit+1,8192))
    while(true) {
        val n=read(buffer,0,minOf(buffer.size,limit-out.size()+1))
        if(n<0)break
        if(n==0) { val one=read();if(one<0)break;if(out.size()==limit)throw IOException("Response too large");out.write(one);continue }
        if(out.size()+n>limit)throw IOException("Response too large")
        out.write(buffer,0,n)
    }
    return out.toByteArray()
}
