package com.example.chess.engine

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSBundle
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfFile

@OptIn(ExperimentalForeignApi::class)
internal actual fun loadEcoOpeningsTsvText(): String? {
  val path = NSBundle.mainBundle.pathForResource("eco_openings", ofType = "tsv", inDirectory = "openings")
    ?: NSBundle.mainBundle.pathForResource("eco_openings", ofType = "tsv")
    ?: return null
  return NSString.stringWithContentsOfFile(path, encoding = NSUTF8StringEncoding, error = null)
}
