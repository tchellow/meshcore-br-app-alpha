package io.github.thatsfguy.meshcore.presentation

import io.github.thatsfguy.meshcore.protocol.RadioStats

/**
 * Wording for the connected radio's own signal readings (issue #6), shown
 * on Settings → Radio.
 *
 * The rules here are about not overstating what the numbers are:
 *  - the noise floor is the one genuinely live value, but 0 means the
 *    firmware has not measured it yet and -120 is a clamp, not a reading;
 *  - "last packet" RSSI/SNR is whichever node the radio decoded last, and
 *    does not move until something new arrives — it is not a meter for
 *    any particular link (Ping is the tool for that).
 */
object SignalReadout {

    fun noiseFloor(dbm: Int): String = when {
        dbm == 0 -> "Measuring…"
        dbm <= RadioStats.NOISE_FLOOR_CLAMP -> "${RadioStats.NOISE_FLOOR_CLAMP} dBm ou menos"
        else -> "$dbm dBm"
    }

    /**
     * The last packet heard, or that nothing has been. With packet counters
     * available, zero received is decisive; without them an all-zero
     * reading is the firmware's untouched initial state.
     */
    fun hasLastPacket(radio: RadioStats.Radio, packets: RadioStats.Packets?): Boolean =
        if (packets != null) packets.received > 0 else radio.lastRssiDbm != 0 || radio.lastSnrDb != 0.0

    fun lastPacket(radio: RadioStats.Radio, packets: RadioStats.Packets?): String {
        if (!hasLastPacket(radio, packets)) return "Nada recebido desde que o rádio foi iniciado"
        return "${radio.lastRssiDbm} dBm · ${MessageSignal.db(radio.lastSnrDb)}"
    }

    /** "1204 recebidos · 9 enviados · 3 erros de recepção", or null without counters. */
    fun counters(packets: RadioStats.Packets?): String? {
        packets ?: return null
        val errors = if (packets.receiveErrors == 1L) "1 erro de recepção" else "${packets.receiveErrors} erros de recepção"
        return "${packets.received} recebidos · ${packets.sent} enviados · $errors"
    }

    /**
     * Noise-floor samples taken while the screen is open. Unmeasured (0)
     * samples are left out: a "max of 0 dBm" would be the firmware's
     * placeholder reported as the loudest moment.
     */
    class NoiseWatch {
        private val samples = ArrayList<Int>()

        data class Summary(val minimum: Int, val maximum: Int, val count: Int)

        fun add(dbm: Int) {
            if (dbm == 0) return
            samples += dbm
            if (samples.size > MAX_SAMPLES) samples.removeAt(0)
        }

        /** "low -118 · high -104 dBm over 12 readings", or null with too few. */
        fun range(): String? {
            if (samples.size < 2) return null
            return "mín. ${samples.min()} · máx. ${samples.max()} dBm em ${samples.size} leituras"
        }

        fun summary(): Summary? =
            if (samples.isEmpty()) null else Summary(samples.min(), samples.max(), samples.size)

        companion object {
            /** Two minutes at the screen's 2 s poll. */
            const val MAX_SAMPLES = 60
        }
    }
}
