package io.github.thatsfguy.meshcore.presentation

/** App-local voltage range used to estimate a pack's charge percentage. */
enum class BatteryChemistry(
    val id: String,
    val label: String,
    val defaultEmptyMillivolts: Int,
    val defaultFullMillivolts: Int,
) {
    LI_ION_1S("li-ion-1s", "Li-ion / LiPo · 1 célula", 3000, 4200),
    LIFEPO4_1S("lifepo4-1s", "LiFePO₄ · 1 célula", 2500, 3650),
    LI_ION_2S("li-ion-2s", "Li-ion / LiPo · 2 células", 6000, 8400),
    LIFEPO4_2S("lifepo4-2s", "LiFePO₄ · 2 células", 5000, 7300),
    CUSTOM("custom", "Personalizada", 3000, 4200);

    companion object {
        fun fromId(id: String?): BatteryChemistry = entries.firstOrNull { it.id == id } ?: LI_ION_1S
    }
}

data class BatteryProfile(
    val chemistry: BatteryChemistry,
    val emptyMillivolts: Int,
    val fullMillivolts: Int,
) {
    val isValid: Boolean
        get() = emptyMillivolts in 500..29_000 &&
            fullMillivolts in 501..30_000 &&
            fullMillivolts - emptyMillivolts >= 200

    companion object {
        fun defaults(chemistry: BatteryChemistry): BatteryProfile = BatteryProfile(
            chemistry = chemistry,
            emptyMillivolts = chemistry.defaultEmptyMillivolts,
            fullMillivolts = chemistry.defaultFullMillivolts,
        )
    }
}
