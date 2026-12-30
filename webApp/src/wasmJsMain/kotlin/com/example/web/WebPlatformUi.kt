@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.example.web

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as SkikoFont
import com.example.chess.platform.NoOpChessHapticPlayer
import com.example.chess.platform.NoOpFeedbackHaptics
import com.example.chess.platform.PlatformChessHapticPlayer
import com.example.chess.platform.PlatformFeedbackHaptics
import com.example.chess.platform.PlatformLogger
import com.example.chess.platform.PlatformTextStore
import com.example.chess.platform.PlatformUi
import com.example.chess.platform.PlatformUiProvider
import com.example.chess.platform.PlatformWaterBoardRefractionDriver
import com.example.chess.platform.PlatformWaterSurfaceDriver
import com.example.chess.storage.KeyValueStore

private const val STORAGE_FILE_PREFIX = "chesslab_file:"
private const val STORAGE_PREF_PREFIX = "chesslab_pref:"
private const val FAILURE_LOG_KEY = "chesslab_failure_logs"
private const val MAX_FAILURE_LOG_CHARS = 256_000

@JsFun("() => { try { return window.localStorage.length; } catch (e) { return 0; } }")
private external fun jsLocalStorageLength(): Int

@JsFun("(i) => { try { return window.localStorage.key(i) || ''; } catch (e) { return ''; } }")
private external fun jsLocalStorageKey(index: Int): String

@JsFun("(k) => { try { const v = window.localStorage.getItem(k); return v === null ? null : String(v); } catch (e) { return null; } }")
private external fun jsLocalStorageGet(key: String): String?

@JsFun("(k, v) => { try { window.localStorage.setItem(k, v); return true; } catch (e) { console.error('localStorage.setItem failed', k, e); return false; } }")
private external fun jsLocalStorageSet(key: String, value: String): Boolean

@JsFun("(k) => { try { if (window.localStorage.getItem(k) === null) return false; window.localStorage.removeItem(k); return true; } catch (e) { return false; } }")
private external fun jsLocalStorageRemove(key: String): Boolean

@JsFun("(msg) => { console.error(msg); }")
private external fun jsConsoleError(message: String)

@JsFun("() => new Date().toISOString().replace('T', ' ').slice(0, 23)")
private external fun jsIsoTimestamp(): String

@JsFun(
  """(text) => {
    try {
      if (navigator && navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
        navigator.clipboard.writeText(text).catch(() => {});
        return;
      }
    } catch (e) {}
    try {
      const ta = document.createElement('textarea');
      ta.value = text;
      ta.style.position = 'fixed';
      ta.style.opacity = '0';
      document.body.appendChild(ta);
      ta.focus();
      ta.select();
      document.execCommand('copy');
      document.body.removeChild(ta);
    } catch (e) {
      console.error('Clipboard copy failed', e);
    }
  }""",
)
private external fun jsCopyToClipboard(text: String)

@JsFun(
  """(onResult) => {
    const finishEmptyOrText = (text) => onResult(text == null ? '' : String(text));
    const retryAfterFocus = () => {
      let done = false;
      const run = () => {
        if (done) return;
        done = true;
        window.removeEventListener('focus', run);
        navigator.clipboard.readText()
          .then(finishEmptyOrText)
          .catch((err) => {
            console.warn('Clipboard read retry failed', err);
            onResult(null);
          });
      };
      if (typeof document.hasFocus === 'function' && document.hasFocus()) {
        setTimeout(run, 0);
      } else {
        window.addEventListener('focus', run, { once: true });
        setTimeout(run, 300);
      }
    };
    try {
      if (navigator && navigator.clipboard && typeof navigator.clipboard.readText === 'function') {
        navigator.clipboard.readText()
          .then(finishEmptyOrText)
          .catch((e) => {
            console.warn('Clipboard read failed', e);
            if (navigator.permissions && typeof navigator.permissions.query === 'function') {
              navigator.permissions.query({ name: 'clipboard-read' })
                .then((status) => {
                  if (status && status.state === 'granted') {
                    retryAfterFocus();
                  } else {
                    onResult(null);
                  }
                })
                .catch(() => onResult(null));
            } else {
              onResult(null);
            }
          });
        return;
      }
    } catch (e) {
      console.warn('Clipboard read failed', e);
    }
    onResult(null);
  }""",
)
private external fun jsReadFromClipboard(onResult: (String?) -> Unit)

@JsFun(
  """(onResult) => {
    try {
      const input = document.createElement('input');
      input.type = 'file';
      input.accept = '.pgn,.txt,application/x-chess-pgn,text/plain';
      input.style.position = 'fixed';
      input.style.left = '-9999px';
      let done = false;
      const finish = (val) => {
        if (done) return;
        done = true;
        if (input.parentNode) input.parentNode.removeChild(input);
        onResult(val);
      };
      input.addEventListener('change', () => {
        const file = input.files && input.files[0];
        if (!file) { finish(null); return; }
        const reader = new FileReader();
        reader.onload = () => finish(typeof reader.result === 'string' ? reader.result : null);
        reader.onerror = () => finish(null);
        reader.readAsText(file, 'utf-8');
      });
      input.addEventListener('cancel', () => finish(null));
      document.body.appendChild(input);
      input.click();
    } catch (e) {
      console.error('PGN picker failed', e);
      onResult(null);
    }
  }""",
)
private external fun jsPickPgnFile(onResult: (String?) -> Unit)

@JsFun(
  """(onEscape) => {
    window.addEventListener('keydown', (e) => {
      if (e.key === 'Escape') {
        const handled = onEscape();
        if (handled) e.preventDefault();
      }
    });
  }""",
)
private external fun jsRegisterEscapeListener(onEscape: () -> Boolean)

@JsFun(
  """(url, onDone) => {
    fetch(url)
      .then((res) => {
        if (!res.ok) throw new Error('HTTP ' + res.status);
        return res.arrayBuffer();
      })
      .then((buf) => {
        const u8 = new Uint8Array(buf);
        let binary = '';
        const chunk = 0x8000;
        for (let i = 0; i < u8.length; i += chunk) {
          binary += String.fromCharCode.apply(null, u8.subarray(i, i + chunk));
        }
        onDone(btoa(binary));
      })
      .catch((err) => {
        console.warn('Font preload failed for ' + url + ':', err);
        onDone(null);
      });
  }""",
)
private external fun jsFetchBinaryBase64(url: String, onDone: (String?) -> Unit)

@JsFun(
  """(url, onDone) => {
    fetch(url)
      .then((res) => {
        if (!res.ok) throw new Error('HTTP ' + res.status);
        return res.text();
      })
      .then((text) => onDone(text))
      .catch((err) => {
        console.warn('Text preload failed for ' + url + ':', err);
        onDone(null);
      });
  }""",
)
private external fun jsFetchText(url: String, onDone: (String?) -> Unit)

@JsFun(
  """(fileName, content) => {
    try {
      const blob = new Blob([content], { type: 'text/plain;charset=utf-8' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = fileName;
      a.style.position = 'fixed';
      a.style.left = '-9999px';
      document.body.appendChild(a);
      a.click();
      document.body.removeChild(a);
      setTimeout(() => URL.revokeObjectURL(url), 1000);
      return true;
    } catch (e) {
      console.error('Backup download failed', e);
      return false;
    }
  }""",
)
private external fun jsDownloadTextFile(fileName: String, content: String): Boolean

@JsFun(
  """(onResult) => {
    try {
      const input = document.createElement('input');
      input.type = 'file';
      input.accept = '.chesslab,.txt,text/plain';
      input.style.position = 'fixed';
      input.style.left = '-9999px';
      let done = false;
      const finish = (val) => {
        if (done) return;
        done = true;
        if (input.parentNode) input.parentNode.removeChild(input);
        onResult(val);
      };
      input.addEventListener('change', () => {
        const file = input.files && input.files[0];
        if (!file) { finish(null); return; }
        const reader = new FileReader();
        reader.onload = () => finish(typeof reader.result === 'string' ? reader.result : null);
        reader.onerror = () => finish(null);
        reader.readAsText(file, 'utf-8');
      });
      input.addEventListener('cancel', () => finish(null));
      document.body.appendChild(input);
      input.click();
    } catch (e) {
      console.error('Backup picker failed', e);
      onResult(null);
    }
  }""",
)
private external fun jsPickBackupFile(onResult: (String?) -> Unit)

@JsFun(
  """(onHide) => {
    document.addEventListener('visibilitychange', () => {
      if (document.visibilityState === 'hidden') onHide();
    });
    window.addEventListener('pagehide', () => onHide());
  }""",
)
internal external fun jsRegisterPageHideListener(onHide: () -> Unit)

@JsFun("(stage) => { if (window.__chesslabBoot) window.__chesslabBoot.setStage(stage); }")
internal external fun jsBootSetStage(stage: String)

@JsFun("(tag, msg) => { if (window.__chesslabBoot) window.__chesslabBoot.reportError(tag, msg); }")
internal external fun jsBootReportError(tag: String, message: String)

@JsFun("() => { if (window.__chesslabBoot) { window.__chesslabBoot.markReady(); return; } const el = document.getElementById('chesslab-loading'); if (el) { el.classList.add('hidden'); setTimeout(() => el.remove(), 260); } }")
internal external fun jsHideLoadingSplash()

internal object WebBackStack {
  private val handlers = ArrayDeque<Pair<Any, () -> Unit>>()
  private var listenerRegistered = false

  fun ensureRegistered() {
    if (listenerRegistered) return
    listenerRegistered = true
    jsRegisterEscapeListener { dispatchBack() }
  }

  fun push(token: Any, onBack: () -> Unit) {
    handlers.removeAll { it.first === token }
    handlers.addLast(token to onBack)
  }

  fun remove(token: Any) {
    handlers.removeAll { it.first === token }
  }

  fun dispatchBack(): Boolean {
    val handler = handlers.lastOrNull()?.second ?: return false
    handler()
    return true
  }
}

internal class LocalStorageTextStore : PlatformTextStore {
  private fun keyFor(relativePath: String): String =
    STORAGE_FILE_PREFIX + relativePath.trimStart('/').replace('\\', '/')

  override fun readText(relativePath: String): String? =
    jsLocalStorageGet(keyFor(relativePath))

  override fun writeText(relativePath: String, content: String) {
    jsLocalStorageSet(keyFor(relativePath), content)
  }

  override fun delete(relativePath: String): Boolean =
    jsLocalStorageRemove(keyFor(relativePath))

  override fun listRelativePaths(directory: String, extension: String): List<String> {
    val normalizedDir = directory.trim('/').replace('\\', '/')
    val dirPrefix = if (normalizedDir.isEmpty()) {
      STORAGE_FILE_PREFIX
    } else {
      "$STORAGE_FILE_PREFIX$normalizedDir/"
    }
    val extSuffix = if (extension.isEmpty()) "" else ".${extension.trimStart('.')}"
    val result = mutableListOf<String>()
    val count = jsLocalStorageLength()
    for (i in 0 until count) {
      val key = jsLocalStorageKey(i)
      if (!key.startsWith(dirPrefix)) continue
      if (extSuffix.isNotEmpty() && !key.endsWith(extSuffix)) continue
      result.add(key.removePrefix(STORAGE_FILE_PREFIX))
    }
    return result.sorted()
  }
}

internal class LocalStorageKeyValueStore : KeyValueStore {
  override fun getString(key: String): String? =
    jsLocalStorageGet(STORAGE_PREF_PREFIX + key)

  override fun putString(key: String, value: String) {
    jsLocalStorageSet(STORAGE_PREF_PREFIX + key, value)
  }
}

internal class WebPlatformUi(
  private val fontBytesByName: Map<String, ByteArray>,
) : PlatformUiProvider {
  private val fontCache = HashMap<String, FontFamily>()

  fun installLogger() {
    PlatformLogger.setErrorHandler { tag, message, throwable ->
      appendFailureLog(tag, message, throwable)
      val fullMsg = message + (throwable?.let { "\n${it.stackTraceToString()}" } ?: "")
      jsConsoleError("[$tag] $fullMsg")
      jsBootReportError(tag, fullMsg)
    }
  }

  private fun appendFailureLog(tag: String, message: String, throwable: Throwable?) {
    val entry = buildString {
      append("=== ")
      append(jsIsoTimestamp())
      append(" [")
      append(tag)
      append("] ===\n")
      append(message)
      append('\n')
      if (throwable != null) {
        append(throwable.stackTraceToString())
        if (!endsWith('\n')) append('\n')
      }
      append('\n')
    }
    val existing = jsLocalStorageGet(FAILURE_LOG_KEY).orEmpty()
    val updated = if (existing.length + entry.length > MAX_FAILURE_LOG_CHARS) {
      existing.takeLast(MAX_FAILURE_LOG_CHARS / 2) + entry
    } else {
      existing + entry
    }
    jsLocalStorageSet(FAILURE_LOG_KEY, updated)
  }

  @Composable
  override fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    val token = remember { Any() }
    val latestOnBack = rememberUpdatedState(onBack)
    DisposableEffect(enabled, token) {
      if (enabled) {
        WebBackStack.push(token) { latestOnBack.value() }
      } else {
        WebBackStack.remove(token)
      }
      onDispose {
        WebBackStack.remove(token)
      }
    }
  }

  @Composable
  override fun rememberFeedbackHaptics(): PlatformFeedbackHaptics = NoOpFeedbackHaptics

  @Composable
  override fun rememberChessHapticPlayer(): PlatformChessHapticPlayer = NoOpChessHapticPlayer

  @Composable
  override fun rememberPgnFilePicker(onResult: (String?) -> Unit): () -> Unit {
    val latestCallback = rememberUpdatedState(onResult)
    return remember {
      { jsPickPgnFile { text -> latestCallback.value(text) } }
    }
  }

  @Composable
  override fun rememberBackupFilePicker(onResult: (String?) -> Unit): () -> Unit {
    val latestCallback = rememberUpdatedState(onResult)
    return remember {
      { jsPickBackupFile { text -> latestCallback.value(text) } }
    }
  }

  @Composable
  override fun rememberBackupFileExporter(
    defaultFileName: String,
    onResult: (Boolean) -> Unit,
  ): (String) -> Unit {
    val latestCallback = rememberUpdatedState(onResult)
    return remember(defaultFileName) {
      { content ->
        latestCallback.value(jsDownloadTextFile(defaultFileName, content))
      }
    }
  }

  override fun loadFontFamily(name: String, includeSemiBold: Boolean): FontFamily {
    val key = "$name:$includeSemiBold"
    fontCache[key]?.let { return it }
    val bytes = fontBytesByName[name]
    val family = if (bytes == null || bytes.isEmpty()) {
      if (name.contains("mono")) FontFamily.Monospace else FontFamily.SansSerif
    } else {
      val fonts = buildList {
        fun weightBytes(suffix: String): ByteArray =
          fontBytesByName["${name}_$suffix"]?.takeIf { it.isNotEmpty() } ?: bytes
        add(SkikoFont(identity = "${name}_normal", data = weightBytes("regular"), weight = FontWeight.Normal))
        add(SkikoFont(identity = "${name}_medium", data = weightBytes("medium"), weight = FontWeight.Medium))
        if (includeSemiBold) {
          add(SkikoFont(identity = "${name}_semibold", data = weightBytes("semibold"), weight = FontWeight.SemiBold))
        }
        add(SkikoFont(identity = "${name}_bold", data = weightBytes("bold"), weight = FontWeight.Bold))
      }
      FontFamily(fonts)
    }
    fontCache[key] = family
    return family
  }

  override fun shareText(subject: String, text: String) {
    jsCopyToClipboard(text)
  }

  override fun readClipboardText(fallback: () -> String?, onResult: (String?) -> Unit) {
    jsReadFromClipboard { text ->
      when {
        text != null -> onResult(text)
        else -> onResult(fallback())
      }
    }
  }

  override fun readFailureLogs(): String =
    jsLocalStorageGet(FAILURE_LOG_KEY).orEmpty()

  override fun syncFailureLogs() = Unit

  override fun clearFailureLogs() {
    jsLocalStorageRemove(FAILURE_LOG_KEY)
  }

  override val supportsNativeWaterShaders: Boolean
    get() = true

  override fun createWaterSurfaceDriver(
    gridCols: Int,
    gridRows: Int,
    agslSource: String,
  ): PlatformWaterSurfaceDriver = WebWaterSurfaceDriver(gridCols, gridRows, agslSource)

  override fun createWaterBoardRefractionDriver(
    gridSize: Int,
    agslSource: String,
  ): PlatformWaterBoardRefractionDriver = WebWaterBoardRefractionDriver(gridSize, agslSource)

  override fun countFailureLogEntries(rawText: String): Int {
    if (rawText.isBlank()) return 0
    return rawText.lineSequence().count { it.startsWith("=== ") && it.endsWith(" ===") }
  }

  companion object {
    val SHARED_FONT_NAMES: List<String> = listOf(
      "roboto_flex",
      "roboto_flex_regular",
      "roboto_flex_medium",
      "roboto_flex_semibold",
      "roboto_flex_bold",
      "dm_sans",
      "space_grotesk",
      "inter",
      "jetbrains_mono",
      "ibm_plex_mono",
      "nunito",
      "outfit",
      "plus_jakarta_sans",
      "cinzel",
      "eb_garamond",
    )

    fun preloadFontsAndInstall(onReady: (WebPlatformUi) -> Unit) {
      val loaded = LinkedHashMap<String, ByteArray>()
      var remaining = SHARED_FONT_NAMES.size + 1
      fun completeOne() {
        remaining -= 1
        if (remaining == 0) {
          onReady(install(loaded))
        }
      }
      jsFetchText("./openings/eco_openings.tsv") { tsv ->
        if (!tsv.isNullOrBlank()) {
          com.example.chess.engine.registerWebEcoOpeningsTsv(tsv)
        } else {
          jsConsoleError("[OpeningBook] Failed to preload required ./openings/eco_openings.tsv")
        }
        completeOne()
      }
      for (fontName in SHARED_FONT_NAMES) {
        jsFetchBinaryBase64("./font/$fontName.ttf") { b64 ->
          if (!b64.isNullOrEmpty()) {
            runCatching { decodeBase64(b64) }.getOrNull()?.let { bytes ->
              if (bytes.isNotEmpty()) loaded[fontName] = bytes
            }
          }
          completeOne()
        }
      }
    }

    private fun install(fontBytes: Map<String, ByteArray>): WebPlatformUi {
      WebBackStack.ensureRegistered()
      return WebPlatformUi(fontBytes).also { ui ->
        ui.installLogger()
        PlatformUi.install(ui)
      }
    }
  }
}

private val BASE64_TABLE: IntArray = IntArray(128) { -1 }.apply {
  for (i in 0..25) {
    this['A'.code + i] = i
    this['a'.code + i] = i + 26
  }
  for (i in 0..9) {
    this['0'.code + i] = i + 52
  }
  this['+'.code] = 62
  this['/'.code] = 63
}

private fun decodeBase64(input: String): ByteArray {
  val clean = input.replace("\n", "").replace("\r", "")
  if (clean.isEmpty()) return ByteArray(0)
  val padding = when {
    clean.endsWith("==") -> 2
    clean.endsWith("=") -> 1
    else -> 0
  }
  val outLen = (clean.length / 4) * 3 - padding
  val out = ByteArray(outLen)
  var outIdx = 0
  var i = 0
  while (i + 3 < clean.length) {
    val c0 = BASE64_TABLE[clean[i].code]
    val c1 = BASE64_TABLE[clean[i + 1].code]
    val c2 = if (clean[i + 2] == '=') 0 else BASE64_TABLE[clean[i + 2].code]
    val c3 = if (clean[i + 3] == '=') 0 else BASE64_TABLE[clean[i + 3].code]
    val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
    if (outIdx < outLen) out[outIdx++] = ((triple shr 16) and 0xff).toByte()
    if (outIdx < outLen) out[outIdx++] = ((triple shr 8) and 0xff).toByte()
    if (outIdx < outLen) out[outIdx++] = (triple and 0xff).toByte()
    i += 4
  }
  return out
}
