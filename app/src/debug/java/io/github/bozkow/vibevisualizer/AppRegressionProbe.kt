package io.github.bozkow.vibevisualizer

import io.github.bozkow.vibevisualizer.core.Vibe
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.core.HostedConfig
import org.json.JSONObject

/** Debug-only, temporary state for silent rendering checks; no player commands or secret dumps. */
internal object AppRegressionProbe {
    private var settings: JSONObject? = null
    private var window: Any? = null
    private var updatePolicy: Any? = null
    private fun policyField() = HostedConfig::class.java.getDeclaredField("updatePolicy").apply { isAccessible = true }
    private fun ambient(value: Boolean) {
        @Suppress("UNCHECKED_CAST")
        val state=io.github.bozkow.vibevisualizer.engine.E::class.java.getDeclaredField("ambient\$delegate").apply { isAccessible=true }
            .get(io.github.bozkow.vibevisualizer.engine.E) as androidx.compose.runtime.MutableState<Boolean>
        state.value=value
    }
    private var savedAmbient = false
    private var saved = false
    private var durationReader: (() -> Double)? = null
    private fun field() = HostedConfig::class.java.getDeclaredField("window").apply { isAccessible = true }
    fun run(mode: String) {
        when(mode) {
            "snapshot" -> if (!saved) { savedAmbient=io.github.bozkow.vibevisualizer.engine.E.ambient; durationReader=io.github.bozkow.vibevisualizer.engine.Lyr.view.durFn; settings=Vibe.settings.toJson(); window=field().get(HostedConfig); updatePolicy=policyField().get(HostedConfig); saved=true }
            "restore" -> {
                CreditsPreview.show("off")
                settings?.let { Vibe.settings.fromJson(it,emptySet()) }
                field().set(HostedConfig,window)
                policyField().set(HostedConfig,updatePolicy)
                HostedConfig::class.java.getDeclaredMethod("update").apply { isAccessible=true }.invoke(HostedConfig)
                io.github.bozkow.vibevisualizer.engine.Lyr.view.durFn=durationReader
                io.github.bozkow.vibevisualizer.engine.AnimatedCover.sync()
                ambient(savedAmbient)
                saved=false; settings=null
            }
            "winter" -> {
                val now=System.currentTimeMillis()
                val json=JSONObject().put("schemaVersion",1).put("expiresAt",java.time.Instant.ofEpochMilli(now+600_000).toString())
                    .put("events",JSONObject().put("winter",JSONObject().put("enabled",true).put("startsAt",java.time.Instant.ofEpochMilli(now-60_000).toString()).put("endsAt",JSONObject.NULL)))
                HostedConfig::class.java.getDeclaredMethod("accept",String::class.java,Boolean::class.javaPrimitiveType)
                    .apply { isAccessible=true }.invoke(HostedConfig,json.toString(),false)
                S.set("winterMode","december");S.set("winterWhen","all")
            }
            "upgrade" -> {
                check(saved) { "Snapshot required before synthetic version policy" }
                val now=System.currentTimeMillis()
                val json=JSONObject().put("schemaVersion",1).put("expiresAt",java.time.Instant.ofEpochMilli(now+600_000).toString())
                    .put("events",JSONObject().put("winter",JSONObject().put("enabled",false).put("startsAt",java.time.Instant.ofEpochMilli(now-60_000).toString()).put("endsAt",JSONObject.NULL)))
                    .put("androidUpdatePolicy",JSONObject().put("enabled",true).put("minimumVersionCode",io.github.bozkow.vibevisualizer.BuildConfig.VERSION_CODE+1))
                HostedConfig::class.java.getDeclaredMethod("accept",String::class.java,Boolean::class.javaPrimitiveType)
                    .apply { isAccessible=true }.invoke(HostedConfig,json.toString(),false)
            }
            "aod" -> { check(saved); S.set("aAmbient",true); ambient(true) }
            "aodState" -> android.util.Log.i("VV-aod", "active=${io.github.bozkow.vibevisualizer.engine.E.ambient}")
            "pipDuration" -> { check(saved); io.github.bozkow.vibevisualizer.engine.Lyr.view.durFn={10.0} }
            "pipCredits" -> {
                val view=io.github.bozkow.vibevisualizer.engine.Lyr.view
                android.util.Log.i("VV-pip-credits", "y=${view.creditsY} alpha=${view.creditsOpacity} visible=${view.creditsShown()} all=${view.allsung}")
            }
            "motionPlay" -> {
                check(saved)
                // The artwork player has audio disabled and never controls music playback.
                val field=io.github.bozkow.vibevisualizer.engine.AnimatedCover::class.java.getDeclaredField("player").apply { isAccessible=true }
                (field.get(io.github.bozkow.vibevisualizer.engine.AnimatedCover) as? androidx.media3.common.Player)?.play()
            }
            "motionBackground" -> {
                val src = io.github.bozkow.vibevisualizer.engine.Visuals.motionFrame
                android.util.Log.i("VV-motion-bg", "source=${src != null} size=${src?.width}x${src?.height} ready=${io.github.bozkow.vibevisualizer.engine.AnimatedCover.ready} frames=${io.github.bozkow.vibevisualizer.engine.Visuals.motionFrameSerial} ${io.github.bozkow.vibevisualizer.engine.AnimatedCover.backgroundFrameDebug()}")
            }
            "lyricPlacement" -> {
                val view = io.github.bozkow.vibevisualizer.engine.Lyr.view
                android.util.Log.i("VV-placement", "height=${view.H} scroll=${view.drawnY} hidden=${io.github.bozkow.vibevisualizer.engine.E.uiHidden}")
            }
            "cutout" -> {
                val view=io.github.bozkow.vibevisualizer.engine.E.activity?.window?.decorView
                val metrics = view?.context?.getSystemService(android.view.WindowManager::class.java)?.currentWindowMetrics
                android.util.Log.i("VV-cutout","size=${view?.width}x${view?.height} native=${view?.rootWindowInsets?.displayCutout?.boundingRects} metrics=${metrics?.windowInsets?.displayCutout?.boundingRects}")
            }
        }
    }
}
