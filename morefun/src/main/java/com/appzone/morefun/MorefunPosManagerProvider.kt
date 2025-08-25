package com.appzone.morefun

import com.cluster.pos.PosManagerCompanion
import com.cluster.pos.PosManagerProvider

class MorefunPosManagerProvider : PosManagerProvider(BuildConfig.LIBRARY_PACKAGE_NAME) {
    override val posManagerCompanion: PosManagerCompanion
        get() = MorefunPosManager
}