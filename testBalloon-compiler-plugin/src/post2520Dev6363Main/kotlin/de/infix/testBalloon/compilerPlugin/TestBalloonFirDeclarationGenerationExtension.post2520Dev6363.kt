package de.infix.testBalloon.compilerPlugin

import org.jetbrains.kotlin.fir.plugin.SimpleFunctionBuildingContext

actual fun SimpleFunctionBuildingContext.setSuspendStatus() {
    status {
        isSuspend = true
    }
}
