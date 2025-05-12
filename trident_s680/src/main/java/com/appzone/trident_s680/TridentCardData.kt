package com.appzone.trident_s680

import com.cluster.pos.card.CardData

internal class TridentCardData : CardData() {
    override var track2 = ""
        set(value) {
            field = if (value.length > 37) {
                value.substring(0, 37)
            } else value
        }
    internal var mIccString = ""
    override val iccString: String get() = mIccString
}