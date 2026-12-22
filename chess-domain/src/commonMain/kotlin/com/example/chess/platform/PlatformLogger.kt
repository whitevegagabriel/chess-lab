package com.example.chess.platform

import kotlin.concurrent.Volatile

/**
 * Lightweight multiplatform-ready logging sink so shared domain code avoids Android Context dependencies.
 * Android registers AppErrorLogger on startup; Linux/CLI tools register stderr.
 * Future iOS/Web targets should install os_log / console.error handlers or use CrossPlatformGaps.missingLoggerStub(target).
 */
@CrossPlatformGap(
  target = PlatformTarget.IOS,
  capability = PlatformCapability.LOGGING,
  dropInContract = "Install platform handler backed by Apple os.Logger / NSLog via PlatformLogger.setErrorHandler",
  notes = "Core sink is pure Kotlin; only the platform sink implementation is deferred for iOS and Web/Wasm.",
)
object PlatformLogger {
  @Volatile
  private var errorHandler: ((tag: String, message: String, throwable: Throwable?) -> Unit)? = null

  fun setErrorHandler(handler: ((tag: String, message: String, throwable: Throwable?) -> Unit)?) {
    errorHandler = handler
  }

  fun logError(tag: String, message: String, throwable: Throwable? = null) {
    val handler = errorHandler
    if (handler != null) {
      handler(tag, message, throwable)
    }
  }
}
