/*
 * YM Mod — диагностика страницы. Внедряется всегда, даже в режиме «без мода»,
 * и ничего не меняет на странице: только запоминает ошибки и по запросу
 * приложения (evaluateJavascript) описывает, что сейчас на экране.
 */
(function () {
  "use strict";

  if (window.__ymmodProbe) return;

  var MAX_ERRORS = 15;
  var errors = [];

  function remember(text) {
    if (errors.length >= MAX_ERRORS) return;
    errors.push(String(text).slice(0, 300));
  }

  window.addEventListener(
    "error",
    function (event) {
      var target = event.target;
      // Ошибки загрузки <script>/<link>/<img> не всплывают, но видны в фазе перехвата.
      if (target && target !== window && (target.src || target.href)) {
        remember("load: " + (target.tagName || "?").toLowerCase() + " " + (target.src || target.href));
        return;
      }
      remember("js: " + (event.message || "error") + (event.filename ? " @ " + event.filename + ":" + event.lineno : ""));
    },
    true,
  );

  window.addEventListener("unhandledrejection", function (event) {
    var reason = event.reason;
    remember("promise: " + (reason && reason.message ? reason.message : String(reason)));
  });

  function visibleText() {
    var body = document.body;
    if (!body) return "";
    return (body.innerText || "").replace(/\s+/g, " ").trim();
  }

  function rounded(value) {
    return Math.round(value * 10) / 10;
  }

  function measure(element) {
    if (!element) return null;
    return {
      clientWidth: element.clientWidth,
      clientHeight: element.clientHeight,
      offsetWidth: element.offsetWidth,
      offsetHeight: element.offsetHeight,
      scrollWidth: element.scrollWidth,
      scrollHeight: element.scrollHeight,
    };
  }

  function hitTestPoints() {
    var width = Math.max(1, window.innerWidth);
    var height = Math.max(1, window.innerHeight);
    var points = [
      { name: "top-left", x: 1, y: 1 },
      { name: "top-right", x: width - 2, y: 1 },
      { name: "center", x: Math.floor(width / 2), y: Math.floor(height / 2) },
      { name: "bottom-left", x: 1, y: height - 2 },
      { name: "bottom-right", x: width - 2, y: height - 2 },
    ];

    return points.map(function (point) {
      point.x = Math.max(0, Math.min(width - 1, point.x));
      point.y = Math.max(0, Math.min(height - 1, point.y));
      return {
        name: point.name,
        x: point.x,
        y: point.y,
        elements: document.elementsFromPoint(point.x, point.y).slice(0, 4).map(function (element) {
          var style = getComputedStyle(element);
          var rect = element.getBoundingClientRect();
          var className = typeof element.className === "string"
            ? element.className
            : element.className && element.className.baseVal || "";
          return {
            tag: (element.tagName || "").toLowerCase(),
            id: String(element.id || "").slice(0, 80),
            className: String(className).replace(/\s+/g, " ").slice(0, 120),
            opacity: style.opacity,
            visibility: style.visibility,
            color: style.color,
            background: style.backgroundColor,
            position: style.position,
            zIndex: style.zIndex,
            pointerEvents: style.pointerEvents,
            overflowX: style.overflowX,
            overflowY: style.overflowY,
            transform: style.transform,
            mixBlendMode: style.mixBlendMode,
            maskImage: (style.maskImage || style.getPropertyValue("-webkit-mask-image") || "none").slice(0, 120),
            maskType: style.getPropertyValue("mask-type").slice(0, 40),
            rect: {
              x: rounded(rect.x),
              y: rounded(rect.y),
              width: rounded(rect.width),
              height: rounded(rect.height),
            },
          };
        }),
      };
    });
  }

  Object.defineProperty(window, "__ymmodProbe", {
    configurable: false,
    enumerable: false,
    writable: false,
    value: function () {
      var text = visibleText();
      var body = document.body;
      var doc = document.documentElement;
      var visualViewport = window.visualViewport;
      return JSON.stringify({
        url: location.href,
        title: document.title,
        readyState: document.readyState,
        elements: document.getElementsByTagName("*").length,
        textLength: text.length,
        text: text.slice(0, 200),
        loader: !!document.querySelector('[class*="MainSuspenseLoader"]'),
        background: body ? getComputedStyle(body).backgroundColor : "",
        width: window.innerWidth,
        height: window.innerHeight,
        devicePixelRatio: window.devicePixelRatio || 1,
        documentElement: measure(doc),
        bodyMetrics: measure(body),
        visualViewport: visualViewport ? {
          width: rounded(visualViewport.width),
          height: rounded(visualViewport.height),
          scale: rounded(visualViewport.scale),
          offsetLeft: rounded(visualViewport.offsetLeft),
          offsetTop: rounded(visualViewport.offsetTop),
          pageLeft: rounded(visualViewport.pageLeft),
          pageTop: rounded(visualViewport.pageTop),
        } : null,
        paywallPresent: !!document.querySelector('[data-buy-subscription-block-portal="true"]'),
        hitTests: hitTestPoints(),
        modLoaded: !!window.__ymmod,
        errors: errors.slice(),
      });
    },
  });
})();
