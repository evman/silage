package dev.silage.app.playback

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VideoOutputTest {
    // Shape of ~/.config/kwinoutputconfig.json (KDE Plasma 6), trimmed.
    private val kwin = """
        [{"name":"outputs","data":[
          {"connectorName":"DP-1","highDynamicRange":false,"scale":1,"mode":{"width":2560,"height":1440}},
          {"connectorName":"DP-3","highDynamicRange":true,"scale":1,"mode":{"width":3840,"height":2160}},
          {"connectorName":"DP-2","highDynamicRange":false,"scale":1.5,"mode":{"width":2560,"height":1440}}
        ]},
        {"name":"setups","data":[
          {"outputs":[{"enabled":true,"outputIndex":0,"position":{"x":0,"y":0}},
                      {"enabled":true,"outputIndex":1,"position":{"x":2560,"y":0}}]},
          {"outputs":[{"enabled":true,"outputIndex":0,"position":{"x":3840,"y":2160}},
                      {"enabled":true,"outputIndex":1,"position":{"x":0,"y":1440}},
                      {"enabled":true,"outputIndex":2,"position":{"x":1076,"y":0}}]}
        ]}]
    """.trimIndent()

    @Test fun picksTheSetupMatchingTheConnectedScreensAndFindsTheOutputUnderAPoint() {
        val outputs = KwinOutputs.parse(kwin, screenOrigins = setOf(3840 to 2160, 0 to 1440, 1076 to 0))
        val under = KwinOutputs.outputAt(outputs, 1920, 2500)
        assertEquals("DP-3", under?.name)
        assertTrue(under!!.hdr)
        // Scale shrinks the logical size: DP-2 is 2560/1.5 wide.
        assertEquals(1707, outputs.first { it.name == "DP-2" }.width)
        assertNull(KwinOutputs.outputAt(outputs, 9000, 9000))
    }

    @Test fun malformedConfigYieldsNoOutputs() {
        assertEquals(emptyList(), KwinOutputs.parse("not json", setOf(0 to 0)))
    }

    @Test fun customCvtModesStillDetectTheHdrMonitor() {
        // Plasma saves the 4K/240 Hz mode using CVT timing fields, without width/height.
        val cvt = kwin.replace("\"width\":3840,\"height\":2160", "\"cvt\":{\"hdisplay\":3840,\"vdisplay\":2160}")
        val outputs = KwinOutputs.parse(cvt, setOf(3840 to 2160, 0 to 1440, 1076 to 0))
        val under = KwinOutputs.outputAt(outputs, 1920, 2500)
        assertEquals(Output("DP-3", 0, 1440, 3840, 2160, true), under)
        assertEquals(VideoOutput.OwnWindow("DP-3"), VideoOutput.choose(7L, under, null))
    }

    @Test fun anUnknownModeOnAnotherMonitorDoesNotDisableHdrDetection() {
        val unknown = kwin.replace("\"width\":2560,\"height\":1440", "\"unknown\":true")
        val outputs = KwinOutputs.parse(unknown, setOf(3840 to 2160, 0 to 1440, 1076 to 0))
        assertEquals("DP-3", KwinOutputs.outputAt(outputs, 1920, 2500)?.name)
        assertTrue(outputs.single().hdr)
    }

    @Test fun hdrMonitorGetsMpvsOwnNativeWindowOnThatMonitor() {
        val out = VideoOutput.choose(wid = 7L, under = Output("DP-3", 0, 0, 1, 1, hdr = true), override = null)
        assertEquals(VideoOutput.OwnWindow("DP-3"), out)
    }

    @Test fun sdrMonitorEmbedsInTheSilageWindow() {
        assertEquals(VideoOutput.Embedded(7L), VideoOutput.choose(7L, Output("DP-1", 0, 0, 1, 1, hdr = false), null))
        assertEquals(VideoOutput.Embedded(7L), VideoOutput.choose(7L, under = null, override = null))
    }

    @Test fun overrideForcesEitherWay() {
        assertEquals(VideoOutput.OwnWindow("DP-1"), VideoOutput.choose(7L, Output("DP-1", 0, 0, 1, 1, false), "on"))
        assertEquals(VideoOutput.Embedded(7L), VideoOutput.choose(7L, Output("DP-3", 0, 0, 1, 1, true), "off"))
        assertEquals(VideoOutput.OwnWindow(null), VideoOutput.choose(null, null, "off"))
    }

    /** Issue #7: with Silage in a normal window, HDR video opens in a normal window too (F makes it fullscreen). */
    @Test fun ownWindowFollowsAWindowedSilage() {
        val o = VideoOutput.OwnWindow("DP-3", fullscreen = false).mpvOptions("Linux")
        assertEquals("no", o["fullscreen"])
        assertEquals("DP-3", o["screen-name"])
        assertEquals("DP-3", o["fs-screen-name"])
        assertEquals("90%x90%", o["autofit-larger"])
        // It takes the Silage window's place: maximized like it, or its size.
        assertEquals("yes", VideoOutput.OwnWindow("DP-3", fullscreen = false, maximized = true).mpvOptions("Linux")["window-maximized"])
        VideoOutput.OwnWindow("DP-3", fullscreen = false, size = 1600 to 900).mpvOptions("Linux").let {
            assertEquals("1600x900", it["geometry"]); assertFalse("autofit-larger" in it); assertFalse("window-maximized" in it)
        }
        assertEquals(VideoOutput.OwnWindow("DP-3", fullscreen = false),
            VideoOutput.choose(7L, Output("DP-3", 0, 0, 1, 1, true), null, fullscreen = false))
    }

    @Test fun ownWindowIsNativeWaylandFullscreenOnTheChosenScreenWithHdrHint() {
        val o = VideoOutput.OwnWindow("DP-3").mpvOptions("Linux")
        assertEquals("yes", o["fullscreen"])
        assertEquals("DP-3", o["fs-screen-name"])
        // Native Wayland for HDR; X11 keeps playback working where Wayland is unavailable.
        assertEquals("waylandvk,x11vk", o["gpu-context"])
        assertEquals("yes", o["target-colorspace-hint"])
        // The launcher's id, so KDE shows Silage's icon (not a generic "W") and groups it with Silage.
        assertEquals("dev.silage.Silage", o["wayland-app-id"])
        assertFalse("wid" in o)
    }

    @Test fun embeddedDrawsIntoTheAppWindow() {
        val o = VideoOutput.Embedded(0x3a00007L).mpvOptions("Linux")
        assertEquals("60817415", o["wid"])
        assertEquals("x11vk", o["gpu-context"])
        assertEquals("no", o["input-vo-keyboard"])
        // mpv's child window would swallow the mouse; Silage handles it instead.
        assertEquals("yes", o["input-cursor-passthrough"])
        assertFalse("fullscreen" in o)
    }

    @Test fun everyOutputUsesHighQualityVideoAndADeepBuffer() {
        for (o in listOf(VideoOutput.Embedded(1).mpvOptions("Linux"), VideoOutput.OwnWindow(null).mpvOptions("Linux"))) {
            assertEquals("gpu-next", o["vo"])
            // VA-API first: probing CUDA with the NVIDIA card absent stalls ~20 s.
            assertEquals("vaapi,auto-safe", o["hwdec"])
            assertEquals("yes", o["cache"])
            assertEquals("1024MiB", o["demuxer-max-bytes"])
            assertEquals("300", o["demuxer-readahead-secs"])
        }
    }

    @Test fun softwareDecodingKeepsTheSelectedVideoOutput() {
        for (output in listOf(VideoOutput.Embedded(1), VideoOutput.OwnWindow("DP-3"))) {
            val normal = playbackMpvOptions(output, paused = false, muted = false)
            val software = playbackMpvOptions(output, paused = false, muted = false, softwareDecoding = true)
            assertEquals(normal + ("hwdec" to "no"), software)
        }
    }

    /** 1080p films on a 4K screen: mpv's high-quality profile and its sharpest upscaler (spec §6.3). */
    @Test fun everyOutputUpscalesWithHighQualityScalers() {
        for (o in listOf(VideoOutput.Embedded(1).mpvOptions("Linux"), VideoOutput.OwnWindow(null).mpvOptions("Linux"))) {
            assertEquals("high-quality", o["profile"])
            assertEquals("ewa_lanczossharp", o["scale"])
            assertEquals("yes", o["deband"])
        }
    }

    /** Windows keeps a smaller read-ahead so playback doesn't hold gigabytes of memory. */
    @Test fun windowsUsesABoundedDemuxerCache() {
        val o = VideoOutput.Embedded(1).mpvOptions("Windows 11")
        assertEquals("384MiB", o["demuxer-max-bytes"])
        assertEquals("64MiB", o["demuxer-max-back-bytes"])
        assertEquals("120", o["demuxer-readahead-secs"])
        assertEquals("yes", o["cache"])
    }
}
