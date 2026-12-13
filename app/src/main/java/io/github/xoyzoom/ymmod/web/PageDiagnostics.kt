package io.github.xoyzoom.ymmod.web

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONException
import org.json.JSONObject

data class ProbeDimensions(
    val clientWidth: Int,
    val clientHeight: Int,
    val offsetWidth: Int,
    val offsetHeight: Int,
    val scrollWidth: Int,
    val scrollHeight: Int,
)

data class ProbeVisualViewport(
    val width: Double,
    val height: Double,
    val scale: Double,
    val offsetLeft: Double,
    val offsetTop: Double,
    val pageLeft: Double,
    val pageTop: Double,
)

data class ProbeRect(
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
)

data class ProbeHitElement(
    val tag: String,
    val id: String,
    val className: String,
    val opacity: String,
    val visibility: String,
    val color: String,
    val background: String,
    val position: String,
    val zIndex: String,
    val pointerEvents: String,
    val overflowX: String,
    val overflowY: String,
    val transform: String,
    val mixBlendMode: String,
    val maskImage: String,
    val maskType: String,
    val rect: ProbeRect,
)

data class ProbeHitTest(
    val name: String,
    val x: Int,
    val y: Int,
    val elements: List<ProbeHitElement>,
)

/** Что `ymmod-probe.js` увидел на странице. */
data class PageProbe(
    val url: String,
    val title: String,
    val readyState: String,
    val elements: Int,
    val textLength: Int,
    val text: String,
    val loader: Boolean,
    val background: String,
    val width: Int,
    val height: Int,
    val devicePixelRatio: Double,
    val documentElement: ProbeDimensions?,
    val bodyMetrics: ProbeDimensions?,
    val visualViewport: ProbeVisualViewport?,
    val paywallPresent: Boolean,
    val hitTests: List<ProbeHitTest>,
    val modLoaded: Boolean,
    val errors: List<String>,
) {
    /** На странице нет текста или висит заставка сайта — пользователь видит пустой экран. */
    val looksEmpty: Boolean get() = loader || textLength < MIN_VISIBLE_TEXT

    companion object {
        private const val MIN_VISIBLE_TEXT = 40

        /** [raw] — результат evaluateJavascript: JSON-строка, закодированная ещё раз как строка JS. */
        fun parse(raw: String?): PageProbe? {
            if (raw.isNullOrEmpty() || raw == "null") return null
            return try {
                val json = JSONObject(if (raw.startsWith("\"")) JSONObject("{\"v\":$raw}").getString("v") else raw)
                val errors = json.optJSONArray("errors")
                PageProbe(
                    url = json.optString("url").take(300),
                    title = json.optString("title").take(200),
                    readyState = json.optString("readyState"),
                    elements = json.optInt("elements"),
                    textLength = json.optInt("textLength"),
                    text = json.optString("text").take(200),
                    loader = json.optBoolean("loader"),
                    background = json.optString("background").take(60),
                    width = json.optInt("width"),
                    height = json.optInt("height"),
                    devicePixelRatio = json.optDouble("devicePixelRatio", 1.0),
                    documentElement = parseDimensions(json.optJSONObject("documentElement")),
                    bodyMetrics = parseDimensions(json.optJSONObject("bodyMetrics")),
                    visualViewport = parseVisualViewport(json.optJSONObject("visualViewport")),
                    paywallPresent = json.optBoolean("paywallPresent"),
                    hitTests = parseHitTests(json.optJSONArray("hitTests")),
                    modLoaded = json.optBoolean("modLoaded"),
                    errors = (0 until (errors?.length() ?: 0)).map { errors!!.optString(it).take(300) },
                )
            } catch (_: JSONException) {
                null
            }
        }

        private fun parseDimensions(json: JSONObject?): ProbeDimensions? = json?.let {
            ProbeDimensions(
                clientWidth = it.optInt("clientWidth"),
                clientHeight = it.optInt("clientHeight"),
                offsetWidth = it.optInt("offsetWidth"),
                offsetHeight = it.optInt("offsetHeight"),
                scrollWidth = it.optInt("scrollWidth"),
                scrollHeight = it.optInt("scrollHeight"),
            )
        }

        private fun parseVisualViewport(json: JSONObject?): ProbeVisualViewport? = json?.let {
            ProbeVisualViewport(
                width = it.optDouble("width"),
                height = it.optDouble("height"),
                scale = it.optDouble("scale"),
                offsetLeft = it.optDouble("offsetLeft"),
                offsetTop = it.optDouble("offsetTop"),
                pageLeft = it.optDouble("pageLeft"),
                pageTop = it.optDouble("pageTop"),
            )
        }

        private fun parseHitTests(array: org.json.JSONArray?): List<ProbeHitTest> {
            if (array == null) return emptyList()
            return (0 until array.length()).mapNotNull { index ->
                val point = array.optJSONObject(index) ?: return@mapNotNull null
                val elements = point.optJSONArray("elements")
                ProbeHitTest(
                    name = point.optString("name").take(30),
                    x = point.optInt("x"),
                    y = point.optInt("y"),
                    elements = (0 until (elements?.length() ?: 0)).mapNotNull { elementIndex ->
                        val element = elements?.optJSONObject(elementIndex) ?: return@mapNotNull null
                        val rect = element.optJSONObject("rect") ?: JSONObject()
                        ProbeHitElement(
                            tag = element.optString("tag").take(20),
                            id = element.optString("id").take(80),
                            className = element.optString("className").take(120),
                            opacity = element.optString("opacity").take(20),
                            visibility = element.optString("visibility").take(20),
                            color = element.optString("color").take(40),
                            background = element.optString("background").take(40),
                            position = element.optString("position").take(20),
                            zIndex = element.optString("zIndex").take(20),
                            pointerEvents = element.optString("pointerEvents").take(20),
                            overflowX = element.optString("overflowX").take(20),
                            overflowY = element.optString("overflowY").take(20),
                            transform = element.optString("transform").take(80),
                            mixBlendMode = element.optString("mixBlendMode").take(30),
                            maskImage = element.optString("maskImage").take(120),
                            maskType = element.optString("maskType").take(40),
                            rect = ProbeRect(
                                x = rect.optDouble("x"),
                                y = rect.optDouble("y"),
                                width = rect.optDouble("width"),
                                height = rect.optDouble("height"),
                            ),
                        )
                    },
                )
            }
        }
    }
}

data class DiagnosticsState(
    val probe: PageProbe? = null,
    val failedRequests: List<String> = emptyList(),
    val consoleErrors: List<String> = emptyList(),
    val mainFrameError: String? = null,
    /** Показать окно диагностики поверх сайта. */
    val visible: Boolean = false,
    /** Окно открылось само, потому что страница пустая. */
    val automatic: Boolean = false,
)

/**
 * Сбор диагностики, когда сайт не показывается: ошибки загрузки, консоль, содержимое экрана.
 * Нужен, потому что разработчик не видит сайт из своего региона и не может проверить приложение сам.
 */
class PageDiagnostics(private val webViewVersion: String, private val deviceInfo: String) {
    private val _state = MutableStateFlow(DiagnosticsState())
    val state: StateFlow<DiagnosticsState> = _state.asStateFlow()

    /** Пользователь закрыл автоматическое окно — до следующей загрузки страницы не показываем. */
    private var dismissedForPage = false

    fun onPageStarted() {
        dismissedForPage = false
        _state.value = DiagnosticsState()
    }

    fun onRequestFailed(description: String, mainFrame: Boolean) {
        _state.value = _state.value.let { current ->
            current.copy(
                failedRequests = (current.failedRequests + description.take(200)).takeLast(MAX_ITEMS),
                mainFrameError = if (mainFrame) description.take(200) else current.mainFrameError,
            )
        }
    }

    fun onConsoleError(message: String) {
        _state.value = _state.value.let {
            it.copy(consoleErrors = (it.consoleErrors + message.take(300)).takeLast(MAX_ITEMS))
        }
    }

    /** Результат проверки страницы через несколько секунд после загрузки. */
    fun onProbe(probe: PageProbe?, automaticCheck: Boolean) {
        val current = _state.value
        val stuck = probe == null || probe.looksEmpty || current.mainFrameError != null
        val showAutomatically = automaticCheck && stuck && !dismissedForPage
        _state.value = current.copy(
            probe = probe,
            visible = current.visible || showAutomatically,
            automatic = if (current.visible) current.automatic else showAutomatically,
        )
    }

    fun show() {
        _state.value = _state.value.copy(visible = true, automatic = false)
    }

    fun hide() {
        dismissedForPage = true
        _state.value = _state.value.copy(visible = false)
    }

    /** Текст для «Поделиться» — его можно переслать разработчику. */
    fun report(safeMode: Boolean): String = buildString {
        val state = _state.value
        appendLine("YM Mod — диагностика")
        appendLine(deviceInfo)
        appendLine("WebView: $webViewVersion")
        appendLine("Режим без мода: ${if (safeMode) "да" else "нет"}")
        state.mainFrameError?.let { appendLine("Ошибка загрузки страницы: $it") }
        val probe = state.probe
        if (probe == null) {
            appendLine("Страница не ответила на проверку (скрипт не выполнился).")
        } else {
            appendLine("Адрес: ${probe.url}")
            appendLine("Заголовок: ${probe.title}")
            appendLine("Состояние: ${probe.readyState}, элементов: ${probe.elements}, экран ${probe.width}x${probe.height}")
            appendLine("Заставка сайта на экране: ${if (probe.loader) "да" else "нет"}")
            appendLine("Фон: ${probe.background}")
            appendLine("Paywall подписки в DOM: ${if (probe.paywallPresent) "да" else "нет"}")
            appendLine("devicePixelRatio: ${probe.devicePixelRatio}")
            probe.documentElement?.let {
                appendLine("documentElement: client ${it.clientWidth}x${it.clientHeight}, offset ${it.offsetWidth}x${it.offsetHeight}, scroll ${it.scrollWidth}x${it.scrollHeight}")
            }
            probe.bodyMetrics?.let {
                appendLine("body: client ${it.clientWidth}x${it.clientHeight}, offset ${it.offsetWidth}x${it.offsetHeight}, scroll ${it.scrollWidth}x${it.scrollHeight}")
            }
            probe.visualViewport?.let {
                appendLine("visualViewport: ${it.width}x${it.height}, scale ${it.scale}, offset ${it.offsetLeft},${it.offsetTop}, page ${it.pageLeft},${it.pageTop}")
            } ?: appendLine("visualViewport: недоступен")
            if (probe.hitTests.isNotEmpty()) {
                appendLine("elementsFromPoint (сверху вниз):")
                probe.hitTests.forEach { point ->
                    appendLine(" ${point.name} (${point.x},${point.y}):")
                    point.elements.forEach { element ->
                        val identity = buildString {
                            append(element.tag.ifEmpty { "?" })
                            if (element.id.isNotEmpty()) append("#${element.id}")
                            if (element.className.isNotEmpty()) append(".${element.className}")
                        }
                        appendLine(
                            "  $identity opacity=${element.opacity} visibility=${element.visibility} " +
                                "color=${element.color} bg=${element.background} pos=${element.position} z=${element.zIndex} " +
                                "rect=${element.rect.x},${element.rect.y},${element.rect.width},${element.rect.height}",
                        )
                        appendLine(
                            "   pointer=${element.pointerEvents} overflow=${element.overflowX}/${element.overflowY} " +
                                "blend=${element.mixBlendMode} transform=${element.transform} " +
                                "mask=${element.maskType}:${element.maskImage}",
                        )
                    }
                }
            }
            appendLine("Скрипт мода загружен: ${if (probe.modLoaded) "да" else "нет"}")
            appendLine("Текст на экране (${probe.textLength} симв.): ${probe.text.ifEmpty { "—" }}")
            if (probe.errors.isNotEmpty()) {
                appendLine("Ошибки страницы:")
                probe.errors.forEach { appendLine(" • $it") }
            }
        }
        if (state.consoleErrors.isNotEmpty()) {
            appendLine("Консоль:")
            state.consoleErrors.forEach { appendLine(" • $it") }
        }
        if (state.failedRequests.isNotEmpty()) {
            appendLine("Не загрузилось:")
            state.failedRequests.forEach { appendLine(" • $it") }
        }
    }.trimEnd()

    private companion object {
        const val MAX_ITEMS = 15
    }
}
