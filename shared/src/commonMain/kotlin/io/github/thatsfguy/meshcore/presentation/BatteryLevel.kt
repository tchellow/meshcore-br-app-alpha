package io.github.thatsfguy.meshcore.presentation

import io.github.thatsfguy.meshcore.protocol.TelemetryReading
import io.github.thatsfguy.meshcore.util.fixed
import kotlin.math.roundToInt

/**
 * A battery percentage ESTIMATED from a voltage.
 *
 * **No MeshCore node sends a percentage.** Every source this app reads
 * is volts: `battery_mv` in the status response, the Cayenne LPP
 * `Voltage` (type 116) a node puts on channel 1 (`TELEM_CHANNEL_SELF`,
 * `src/helpers/SensorManager.h:10`; written as
 * `telemetry.addVoltage(TELEM_CHANNEL_SELF, getBattMilliVolts() / 1000.0f)`
 * in `examples/simple_repeater/MyMesh.cpp:244` and its room-server,
 * sensor and companion siblings), and `RESP_CODE_BATT_AND_STORAGE`.
 * Checked against firmware `main` at a366955 (2026-09-30).
 *
 * Without a saved app profile, the fallback is a straight line from
 * 3000 to 4200 mV, matching the firmware's default build values. Firmware
 * variants can override these limits, so an app-local [BatteryProfile]
 * lets the operator select chemistry and pack range without pretending
 * that the firmware itself was changed. The estimate remains linear and
 * is marked with `~`.
 *
 * The default profile only accepts a plausible single-cell range. A
 * custom profile supplies its own plausible window for multi-cell packs;
 * a board with no battery sense reports 0, for which voltage alone is
 * the honest answer.
 */
object BatteryLevel {

    /** Firmware defaults (`UITask.cpp`, `BATT_MIN/MAX_MILLIVOLTS`). */
    const val EMPTY_MV = 3000
    const val FULL_MV = 4200

    /**
     * The window in which a reading is believed to be one Li-ion cell.
     * Below it is "no sense line"; above it is USB rail, 2S, or solar.
     */
    const val PLAUSIBLE_MIN_MV = 2500
    const val PLAUSIBLE_MAX_MV = 4500

    /** LPP channel a node uses for its own supply (`TELEM_CHANNEL_SELF`). */
    const val SELF_CHANNEL = 1

    /** Cayenne LPP voltage (`LPP_VOLTAGE`, 116). */
    const val LPP_VOLTAGE = 0x74

    /** 0–100, or null when the voltage does not look like one cell. */
    fun percent(millivolts: Int): Int? {
        if (millivolts !in PLAUSIBLE_MIN_MV..PLAUSIBLE_MAX_MV) return null
        return percent(millivolts, BatteryProfile.defaults(BatteryChemistry.LI_ION_1S))
    }

    /** Estimate charge from a locally selected pack-voltage range. */
    fun percent(millivolts: Int, profile: BatteryProfile): Int? {
        if (millivolts <= 0 || !profile.isValid) return null
        val headroom = 500
        if (millivolts < profile.emptyMillivolts - headroom ||
            millivolts > profile.fullMillivolts + headroom
        ) return null
        // Same integer arithmetic as the firmware, truncation included.
        val p = ((millivolts - profile.emptyMillivolts) * 100) /
            (profile.fullMillivolts - profile.emptyMillivolts)
        return p.coerceIn(0, 100)
    }

    /** "3.92 V · ~76%", or "3.92 V" when no estimate is believable. */
    fun label(millivolts: Int): String {
        val volts = fixed(millivolts / 1000.0, 2) + " V"
        val p = percent(millivolts) ?: return volts
        return "$volts · ~$p%"
    }

    fun label(millivolts: Int, profile: BatteryProfile): String {
        val volts = fixed(millivolts / 1000.0, 2) + " V"
        val p = percent(millivolts, profile) ?: return volts
        return "$volts · ~$p%"
    }

    /**
     * True for the node's own supply voltage in a telemetry reply. Only
     * that reading is a battery: a sensor node can publish other
     * voltages (an INA219 bus, a solar panel) on other channels, and a
     * percentage beside those would be invented.
     */
    fun isSelfBattery(reading: TelemetryReading): Boolean =
        reading.channel == SELF_CHANNEL && reading.type == LPP_VOLTAGE

    /** Millivolts from an LPP voltage (0.01 V resolution). */
    fun millivolts(reading: TelemetryReading): Int = (reading.value * 1000).roundToInt()
}
