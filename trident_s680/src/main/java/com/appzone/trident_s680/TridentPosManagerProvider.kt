package com.appzone.trident_s680

import com.cluster.pos.PosManagerCompanion
import com.cluster.pos.PosManagerProvider

class TridentPosManagerProvider : PosManagerProvider(BuildConfig.LIBRARY_PACKAGE_NAME) {
    override val posManagerCompanion: PosManagerCompanion
        get() = TridentPosManager
}