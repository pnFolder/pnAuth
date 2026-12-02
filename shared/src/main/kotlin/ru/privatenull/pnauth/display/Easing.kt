package ru.privatenull.pnauth.display

import java.time.Duration
import java.util.Optional
import java.util.UUID

enum class Easing {
    LINEAR {
        override fun apply(progress: Float) = progress
    },
    EASE_IN {
        override fun apply(progress: Float) = progress * progress
    },
    EASE_OUT {
        override fun apply(progress: Float) = 1F - (1F - progress) * (1F - progress)
    },
    EASE_IN_OUT {
        override fun apply(progress: Float) = if (progress <
            .5F
        ) {
            2F * progress * progress
        } else {
            1F - Math.pow((-2F * progress + 2F).toDouble(), 2.0).toFloat() / 2F
        }
    }, ;

    abstract fun apply(progress: Float): Float
}
