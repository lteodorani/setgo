package com.emom.timer.cast

import com.emom.timer.domain.BarStyle
import com.emom.timer.data.Settings
import com.emom.timer.domain.TimerConfig
import com.emom.timer.domain.WorkoutEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CastSnapshotTest {
    private var now = 1_000L

    private fun snapshot(config: TimerConfig, runMs: Long): CastSnapshot {
        val engine = WorkoutEngine { now }
        engine.load(config)
        engine.start()
        now += runMs
        return CastSnapshot.of(engine.state.value!!, Settings(), now)
    }

    /** Field names and values here are what receiver.js reads. */
    @Test fun jsonMatchesWhatTheReceiverReads() {
        val config = TimerConfig("id", "Legs", 1, 2, 1, listOf("10 squats"), barStyle = BarStyle.SEGMENTED_RING)
        val json = Json.parseToJsonElement(snapshot(config, 80_000).toJson()).jsonObject
        fun text(key: String) = json.getValue(key).jsonPrimitive.content
        assertEquals("Legs", text("name"))
        assertEquals("EMOM", text("mode"))
        assertEquals("RUNNING", text("status"))
        assertEquals("70000", text("elapsedMs"))
        assertEquals("0", text("leadInMs"))
        assertEquals("10000", text("leadInTotalMs"))
        assertEquals("180000", text("totalMs"))
        assertEquals("2", text("rounds"))
        assertEquals("0", text("setsDone"))
        assertEquals("SEGMENTED_RING", text("barStyle"))
        assertEquals("10 squats", json.getValue("notes").jsonArray[0].jsonPrimitive.content)
        assertEquals("#C6FF00", json.getValue("colors").jsonObject.getValue("accent").jsonPrimitive.content)
        val rest = json.getValue("phases").jsonArray[1].jsonObject
        assertEquals("REST", rest.getValue("phase").jsonPrimitive.content)
        assertEquals("60000", rest.getValue("startMs").jsonPrimitive.content)
        assertEquals("60000", rest.getValue("durationMs").jsonPrimitive.content)
    }

    @Test fun largestWorkoutFitsTheCastMessageLimit() {
        val config = TimerConfig("id", "x".repeat(500), 60, 99, 60, List(99) { "€".repeat(500) })
        assertTrue(snapshot(config, 0).toJson().toByteArray().size < 64_000)
    }
}
