(function () {
  if (window.__meruToolsLoaded) return;
  window.__meruToolsLoaded = true;

  let port = null;
  const seenMedia = new Set();

  function safePost(payload) {
    if (!port) return;
    try {
      port.postMessage(payload);
    } catch (_) {}
  }

  function connectNative() {
    try {
      port = browser.runtime.connectNative("meruTools");
      port.onMessage.addListener((msg) => {
        if (!msg || typeof msg !== "object") return;
        switch (msg.type) {
          case "apply_cosmetics":
            applyCosmeticStyles(msg.css || "");
            break;
          case "inject_css":
            injectCustomCss(msg.css || "");
            break;
          case "reset_css":
            removeStyleNode("meru-live-custom-css");
            safePost({ type: "console_event", level: "info", message: "[Meru] Custom CSS cleared" });
            break;
          case "eval_js":
            evaluateUserJs(msg.code || "");
            break;
          case "rescan_media":
            scanMedia(true);
            break;
          case "toggle_reader_mode":
            toggleReaderMode(Boolean(msg.enabled), Boolean(msg.dark));
            break;
          case "apply_force_dark":
            applyForceDark(Boolean(msg.enabled));
            break;
          case "apply_privacy_guards":
            syncLivePrivacyGuards(msg);
            break;
          case "apply_media_settings":
            applyMediaSettings(msg);
            break;
          case "set_playback_speed":
            applyPlaybackSpeedNow(Number(msg.speed) || 1.0);
            break;
          case "seek_media_delta":
            seekActiveMediaByDelta(Number(msg.deltaSeconds) || 0);
            break;
        }
      });
      port.onDisconnect.addListener(() => {
        port = null;
      });
      safePost({ type: "ready", url: location.href });
    } catch (_) {
      port = null;
    }
  }

  function upsertStyleNode(id, cssText) {
    let style = document.getElementById(id);
    if (!cssText) {
      if (style) style.remove();
      return;
    }
    if (!style) {
      style = document.createElement("style");
      style.id = id;
      (document.head || document.documentElement).appendChild(style);
    }
    style.textContent = cssText;
  }

  function removeStyleNode(id) {
    const style = document.getElementById(id);
    if (style) style.remove();
  }

  function applyCosmeticStyles(cssText) {
    upsertStyleNode("meru-cosmetic-shields", cssText);
  }

  function isPageAlreadyDark() {
    try {
      const candidates = [document.body, document.documentElement].filter(Boolean);
      for (const el of candidates) {
        const bg = getComputedStyle(el).backgroundColor;
        if (!bg || bg === "transparent" || bg === "rgba(0, 0, 0, 0)") continue;
        const m = bg.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)/);
        if (m) {
          const r = parseInt(m[1], 10) / 255;
          const g = parseInt(m[2], 10) / 255;
          const b = parseInt(m[3], 10) / 255;
          const lum = 0.2126 * r + 0.7152 * g + 0.0722 * b;
          return lum < 0.28;
        }
      }
    } catch (_) {}
    return false;
  }

  function applyForceDark(enabled) {
    if (!enabled) {
      removeStyleNode("meru-force-dark-css");
      return;
    }
    if (isPageAlreadyDark()) {
      removeStyleNode("meru-force-dark-css");
      return;
    }
    const darkCss =
      "html { color-scheme: dark !important; background-color: #0e1116 !important; filter: invert(0.92) hue-rotate(180deg) !important; } " +
      "img, picture, video, canvas, svg, iframe, embed, object, [style*='background-image'], #meru-reader-overlay { filter: invert(1) hue-rotate(180deg) !important; } " +
      "img img, video img, picture img, svg image { filter: none !important; }";
    upsertStyleNode("meru-force-dark-css", darkCss);
  }

  function syncLivePrivacyGuards(msg) {
    try {
      const cfg = {
        disableWebGl: Boolean(msg.disableWebGl),
        canvasProtection: Boolean(msg.canvasProtection),
        timingApiProtection: Boolean(msg.timingApiProtection),
        hideTimezone: Boolean(msg.hideTimezone),
        disableWebRtc: Boolean(msg.disableWebRtc)
      };
      const anyActive = cfg.disableWebGl || cfg.canvasProtection || cfg.timingApiProtection || cfg.hideTimezone || cfg.disableWebRtc;
      const script = document.createElement("script");
      if (anyActive) {
        script.textContent =
          "(function(c){try{" +
          "window.__meruPrivacyCfg=c;" +
          "if(window.__meruPrivacyInstalled)return;" +
          "window.__meruPrivacyInstalled=true;" +
          "var seed=Math.floor(Math.random()*2147483647)||1337;" +
          "function r(n){var x=Math.sin(seed+n)*10000;return x-Math.floor(x);}" +
          "var ogc=HTMLCanvasElement.prototype.getContext;" +
          "if(typeof ogc==='function'){HTMLCanvasElement.prototype.getContext=function(t){var a=window.__meruPrivacyCfg;if(a&&a.disableWebGl&&typeof t==='string'&&/^(experimental-)?webgl2?(-compute)?$/i.test(t))return null;return ogc.apply(this,arguments);};}" +
          "function noise(d){if(!d||d.length<4)return;var pc=Math.floor(d.length/4),st=Math.max(1,Math.floor(pc/16));for(var i=0;i<pc;i+=st){var k=i*4;if(d[k+3]===0)continue;var v=d[k]+(r(i+1)>0.5?1:-1);d[k]=v<0?1:(v>255?254:v);}}" +
          "var ogid=CanvasRenderingContext2D.prototype.getImageData;" +
          "if(typeof ogid==='function'){CanvasRenderingContext2D.prototype.getImageData=function(){var im=ogid.apply(this,arguments);var a=window.__meruPrivacyCfg;if(a&&a.canvasProtection&&im&&im.data){try{noise(im.data);}catch(_){}}return im;};}" +
          "function cl(cv){var w=cv.width,h=cv.height;if(!w||!h)return cv;var cp=document.createElement('canvas');cp.width=w;cp.height=h;var cx=ogc.call(cp,'2d');if(!cx)return cv;cx.drawImage(cv,0,0);var im=ogid.call(cx,0,0,w,h);noise(im.data);cx.putImageData(im,0,0);return cp;}" +
          "var otd=HTMLCanvasElement.prototype.toDataURL;" +
          "if(typeof otd==='function'){HTMLCanvasElement.prototype.toDataURL=function(){var a=window.__meruPrivacyCfg;if(a&&a.canvasProtection){try{return otd.apply(cl(this),arguments);}catch(_){}}return otd.apply(this,arguments);};}" +
          "var otb=HTMLCanvasElement.prototype.toBlob;" +
          "if(typeof otb==='function'){HTMLCanvasElement.prototype.toBlob=function(){var a=window.__meruPrivacyCfg;if(a&&a.canvasProtection){try{return otb.apply(cl(this),arguments);}catch(_){}}return otb.apply(this,arguments);};}" +
          "if(window.performance&&typeof performance.now==='function'){var opn=performance.now.bind(performance);performance.now=function(){var t=opn();var a=window.__meruPrivacyCfg;return(a&&a.timingApiProtection)?Math.floor(t/10)*10:t;};}" +
          "var odn=Date.now;Date.now=function(){var t=odn();var a=window.__meruPrivacyCfg;return(a&&a.timingApiProtection)?Math.floor(t/10)*10:t;};" +
          "var otz=Date.prototype.getTimezoneOffset;Date.prototype.getTimezoneOffset=function(){var a=window.__meruPrivacyCfg;return(a&&a.hideTimezone)?0:otz.apply(this,arguments);};" +
          "if(typeof Intl!=='undefined'&&Intl.DateTimeFormat&&Intl.DateTimeFormat.prototype){var oro=Intl.DateTimeFormat.prototype.resolvedOptions;Intl.DateTimeFormat.prototype.resolvedOptions=function(){var o=oro.apply(this,arguments);var a=window.__meruPrivacyCfg;if(a&&a.hideTimezone&&o&&typeof o==='object'){try{o.timeZone='UTC';}catch(_){}}return o;};}" +
          "['RTCPeerConnection','webkitRTCPeerConnection','mozRTCPeerConnection'].forEach(function(p){if(p in window&&typeof window[p]==='function'){var o=window[p];try{var w=function(){var a=window.__meruPrivacyCfg;if(a&&a.disableWebRtc)throw new DOMException('WebRTC is disabled','NotAllowedError');return new (Function.prototype.bind.apply(o,[null].concat(Array.prototype.slice.call(arguments))))();};w.prototype=o.prototype;Object.defineProperty(window,p,{configurable:true,writable:true,value:w});}catch(_){}}});" +
          "}catch(_){}})(" + JSON.stringify(cfg) + ");";
      } else {
        script.textContent = "window.__meruPrivacyCfg=" + JSON.stringify(cfg) + ";";
      }
      (document.documentElement || document.head || document).appendChild(script);
      script.remove();
    } catch (_) {}
  }

  function injectCustomCss(cssText) {
    upsertStyleNode("meru-live-custom-css", cssText);
    safePost({ type: "console_event", level: "info", message: "[Meru] Applied live CSS (" + cssText.length + " chars)" });
  }

  function extractReaderParagraphs() {
    const candidates = [
      document.querySelector("article"),
      document.querySelector("main"),
      document.querySelector("[role='main']"),
      document.body
    ].filter(Boolean);

    let bestRoot = document.body;
    let bestScore = -1;
    for (const root of candidates) {
      const blocks = root.querySelectorAll("p, h1, h2, h3, blockquote, pre, li");
      let score = 0;
      blocks.forEach((b) => {
        const len = (b.innerText || "").trim().length;
        if (len > 30) score += len;
      });
      if (score > bestScore) {
        bestScore = score;
        bestRoot = root;
      }
    }

    const out = [];
    const nodes = (bestRoot || document.body).querySelectorAll("h1, h2, h3, p, blockquote, pre");
    const seen = new Set();
    nodes.forEach((el) => {
      if (el.closest("nav, header, footer, aside, script, style")) return;
      const text = (el.innerText || "").trim();
      if (text.length < 25 || seen.has(text)) return;
      seen.add(text);
      out.push({ tag: el.tagName.toLowerCase(), text: text });
    });
    return out.slice(0, 180);
  }

  function toggleReaderMode(enabled, isDark) {
    const existing = document.getElementById("meru-reader-overlay");
    if (!enabled) {
      if (existing) existing.remove();
      document.documentElement.style.overflow = "";
      safePost({ type: "reader_mode_changed", enabled: false });
      return;
    }

    if (existing) existing.remove();
    const blocks = extractReaderParagraphs();
    const bg = isDark ? "#0A0B0D" : "#F4F5F7";
    const card = isDark ? "#121519" : "#FFFFFF";
    const fg = isDark ? "#F2F4F7" : "#111317";
    const muted = isDark ? "#8D95A0" : "#555D68";
    const accent = isDark ? "#E4E7EC" : "#181B20";
    const border = isDark ? "#282D33" : "#D5D9E0";

    const overlay = document.createElement("div");
    overlay.id = "meru-reader-overlay";
    overlay.style.cssText =
      "position:fixed;inset:0;z-index:2147483647;overflow-y:auto;-webkit-overflow-scrolling:touch;" +
      "background:" + bg + ";color:" + fg + ";font-family:system-ui,-apple-system,sans-serif;" +
      "padding:24px 20px 72px;box-sizing:border-box;";

    const wrap = document.createElement("div");
    wrap.style.cssText = "max-width:680px;margin:0 auto;";

    const topRow = document.createElement("div");
    topRow.style.cssText =
      "display:flex;align-items:center;justify-content:space-between;gap:12px;margin-bottom:20px;" +
      "padding-bottom:12px;border-bottom:1px solid " + border + ";";

    const badge = document.createElement("span");
    badge.textContent = "MERU READER · " + (location.hostname || "").replace(/^www\./, "");
    badge.style.cssText = "font-size:12px;font-weight:600;letter-spacing:0.06em;color:" + accent + ";";

    const exitBtn = document.createElement("button");
    exitBtn.textContent = "Exit Reader";
    exitBtn.style.cssText =
      "background:" + card + ";color:" + fg + ";border:1px solid " + border + ";" +
      "border-radius:999px;padding:7px 14px;font-size:13px;font-weight:600;cursor:pointer;";
    exitBtn.addEventListener("click", () => toggleReaderMode(false, isDark));

    topRow.appendChild(badge);
    topRow.appendChild(exitBtn);
    wrap.appendChild(topRow);

    const h1 = document.createElement("h1");
    h1.textContent = document.title || location.hostname;
    h1.style.cssText = "font-size:26px;line-height:1.3;font-weight:700;margin:0 0 18px;color:" + fg + ";";
    wrap.appendChild(h1);

    if (blocks.length === 0) {
      const empty = document.createElement("p");
      empty.textContent = "This page does not have enough article text for Reader Mode.";
      empty.style.cssText = "font-size:16px;line-height:1.65;color:" + muted + ";";
      wrap.appendChild(empty);
    } else {
      blocks.forEach((item) => {
        const node = document.createElement(item.tag === "pre" ? "pre" : item.tag === "blockquote" ? "blockquote" : item.tag.startsWith("h") ? "h2" : "p");
        node.textContent = item.text;
        if (item.tag.startsWith("h")) {
          node.style.cssText = "font-size:20px;line-height:1.35;font-weight:650;margin:24px 0 10px;color:" + fg + ";";
        } else if (item.tag === "blockquote") {
          node.style.cssText = "font-size:17px;line-height:1.65;margin:16px 0;padding:10px 16px;border-left:3px solid " + accent + ";background:" + card + ";color:" + muted + ";border-radius:0 10px 10px 0;";
        } else if (item.tag === "pre") {
          node.style.cssText = "font-size:13px;line-height:1.5;overflow-x:auto;padding:12px;background:" + card + ";border:1px solid " + border + ";border-radius:10px;";
        } else {
          node.style.cssText = "font-size:18px;line-height:1.72;margin:0 0 16px;color:" + fg + ";";
        }
        wrap.appendChild(node);
      });
    }

    overlay.appendChild(wrap);
    (document.body || document.documentElement).appendChild(overlay);
    document.documentElement.style.overflow = "hidden";
    safePost({ type: "reader_mode_changed", enabled: true });
  }

  function evaluateUserJs(code) {
    if (!code || !code.trim()) return;
    try {
      const fn = new Function(code);
      const result = fn();
      const formatted = formatArg(result);
      safePost({ type: "console_event", level: "result", message: "=> " + formatted });
    } catch (err) {
      safePost({
        type: "console_event",
        level: "error",
        message: (err && err.stack) ? String(err.stack) : String(err)
      });
    }
  }

  function formatArg(arg) {
    if (arg === undefined) return "undefined";
    if (arg === null) return "null";
    if (typeof arg === "string") return arg;
    if (typeof arg === "number" || typeof arg === "boolean") return String(arg);
    try {
      return JSON.stringify(arg);
    } catch (_) {
      return String(arg);
    }
  }

  function hookConsole() {
    ["log", "info", "warn", "error"].forEach((level) => {
      const orig = console[level];
      console[level] = function (...args) {
        try {
          safePost({
            type: "console_event",
            level: level,
            message: args.map(formatArg).join(" ")
          });
        } catch (_) {}
        if (typeof orig === "function") {
          return orig.apply(console, args);
        }
      };
    });

    window.addEventListener("error", (event) => {
      safePost({
        type: "console_event",
        level: "error",
        message: event.message || "Uncaught page error"
      });
    });
  }

  function reportMedia(rawUrl, kind) {
    if (!rawUrl || typeof rawUrl !== "string") return;
    const trimmed = rawUrl.trim();
    if (!trimmed || trimmed.startsWith("blob:") && trimmed.length < 10) return;
    let resolved = trimmed;
    try {
      resolved = new URL(trimmed, location.href).href;
    } catch (_) {}
    if (seenMedia.has(resolved)) return;
    seenMedia.add(resolved);
    safePost({
      type: "media_detected",
      url: resolved,
      kind: kind
    });
  }

  function classifyKind(url, fallback) {
    const lower = (url || "").toLowerCase();
    if (lower.includes(".m3u8")) return "HLS (.m3u8)";
    if (lower.includes(".mpd")) return "DASH (.mpd)";
    if (lower.includes(".mp4") || lower.includes(".webm")) return "Video";
    if (lower.includes(".mp3") || lower.includes(".m4a") || lower.includes(".ogg")) return "Audio";
    return fallback;
  }

  function scanMedia(reset) {
    if (reset) seenMedia.clear();
    try {
      document.querySelectorAll("video, audio").forEach((el) => {
        const tag = el.tagName.toLowerCase();
        const fallback = tag === "audio" ? "Audio" : "Video";
        if (el.currentSrc) reportMedia(el.currentSrc, classifyKind(el.currentSrc, fallback));
        if (el.src) reportMedia(el.src, classifyKind(el.src, fallback));
        el.querySelectorAll("source").forEach((s) => {
          if (s.src) reportMedia(s.src, classifyKind(s.src, fallback));
        });
      });

      document.querySelectorAll("a[href], link[href]").forEach((el) => {
        const href = el.getAttribute("href") || "";
        if (/\.(m3u8|mpd|mp4|webm|mp3|m4a)(\?|#|$)/i.test(href)) {
          reportMedia(href, classifyKind(href, "Stream"));
        }
      });

      if (window.performance && typeof performance.getEntriesByType === "function") {
        performance.getEntriesByType("resource").forEach((entry) => {
          const name = entry.name || "";
          if (/\.(m3u8|mpd|mp4|webm|mp3|m4a)(\?|#|$)/i.test(name)) {
            reportMedia(name, classifyKind(name, "Stream"));
          }
        });
      }
    } catch (_) {}
  }

  let lastPwaKey = "";
  async function detectPwaManifest() {
    try {
      if (location.protocol !== "https:" && location.hostname !== "localhost" && location.hostname !== "127.0.0.1") {
        return;
      }
      const manifestLink = document.querySelector('link[rel~="manifest"]');
      const appleCapable = document.querySelector('meta[name="apple-mobile-web-app-capable"]');
      const mobileCapable = document.querySelector('meta[name="mobile-web-app-capable"]');
      const appNameMeta = document.querySelector('meta[name="application-name"], meta[name="apple-mobile-web-app-title"]');
      const themeMeta = document.querySelector('meta[name="theme-color"]');

      let manifestUrl = "";
      if (manifestLink && manifestLink.getAttribute("href")) {
        try {
          manifestUrl = new URL(manifestLink.getAttribute("href"), location.href).href;
        } catch (_) {}
      }

      const hasWebAppMeta =
        (appleCapable && (appleCapable.getAttribute("content") || "").toLowerCase() === "yes") ||
        (mobileCapable && (mobileCapable.getAttribute("content") || "").toLowerCase() === "yes");

      let hasServiceWorker = false;
      try {
        if (navigator.serviceWorker && typeof navigator.serviceWorker.getRegistrations === "function") {
          const regs = await navigator.serviceWorker.getRegistrations();
          hasServiceWorker = Array.isArray(regs) && regs.length > 0;
        }
      } catch (_) {}

      let appName = (appNameMeta && appNameMeta.getAttribute("content")) || "";
      let startUrl = location.href;
      let themeColor = (themeMeta && themeMeta.getAttribute("content")) || "";
      let manifestValid = false;

      if (manifestUrl) {
        manifestValid = true;
        try {
          const controller = typeof AbortController !== "undefined" ? new AbortController() : null;
          const timer = controller ? setTimeout(() => controller.abort(), 3000) : null;
          const resp = await fetch(manifestUrl, {
            credentials: "same-origin",
            signal: controller ? controller.signal : undefined
          });
          if (timer) clearTimeout(timer);
          if (resp && resp.ok) {
            const data = await resp.json();
            if (data && typeof data === "object") {
              if (typeof data.short_name === "string" && data.short_name.trim()) {
                appName = data.short_name.trim();
              } else if (typeof data.name === "string" && data.name.trim()) {
                appName = data.name.trim();
              }
              if (typeof data.start_url === "string" && data.start_url.trim()) {
                try {
                  startUrl = new URL(data.start_url, manifestUrl).href;
                } catch (_) {}
              }
              if (typeof data.theme_color === "string" && data.theme_color.trim()) {
                themeColor = data.theme_color.trim();
              }
            }
          }
        } catch (_) {}
      }

      const isPwaCompatible = Boolean(manifestValid || hasWebAppMeta || hasServiceWorker);
      if (!isPwaCompatible) return;

      if (!appName) {
        appName = (document.title || "").split(/\s+[|\-–—·]\s+/)[0].trim() || location.hostname.replace(/^www\./, "");
      }

      const key = `${isPwaCompatible}|${manifestUrl}|${appName}|${startUrl}|${themeColor}`;
      if (key === lastPwaKey) return;
      lastPwaKey = key;

      safePost({
        type: "pwa_detected",
        isPwaCompatible: true,
        manifestUrl: manifestUrl,
        appName: appName.slice(0, 60),
        startUrl: startUrl,
        themeColor: themeColor.slice(0, 32)
      });
    } catch (_) {}
  }

  let autoDetectStreams = true;
  let preferredPlaybackSpeed = 1.0;
  let backgroundAudioEnabled = true;

  function applyMediaSettings(msg) {
    try {
      if (typeof msg.autoDetectStreams === "boolean") {
        autoDetectStreams = msg.autoDetectStreams;
      }
      if (typeof msg.defaultPlaybackSpeed === "number" && isFinite(msg.defaultPlaybackSpeed)) {
        preferredPlaybackSpeed = Math.max(0.25, Math.min(4.0, msg.defaultPlaybackSpeed));
      }
      if (typeof msg.backgroundAudioPlayback === "boolean") {
        backgroundAudioEnabled = msg.backgroundAudioPlayback;
      }

      // Sync lightweight background playback visibility guard & default playback speed into page world
      const cfg = {
        bgAudio: backgroundAudioEnabled,
        speed: preferredPlaybackSpeed
      };
      const script = document.createElement("script");
      script.textContent =
        "(function(c){try{" +
        "window.__meruMediaCfg=c;" +
        "if(c.speed && c.speed!==1){document.querySelectorAll('video,audio').forEach(function(m){try{if(!m.paused)m.playbackRate=c.speed;}catch(_){}});}" +
        "if(window.__meruMediaGuardInstalled)return;" +
        "window.__meruMediaGuardInstalled=true;" +
        "document.addEventListener('play',function(e){try{var t=e&&e.target;var cfg=window.__meruMediaCfg;if(t&&(t.tagName==='VIDEO'||t.tagName==='AUDIO')&&cfg&&cfg.speed&&cfg.speed!==1){if(Math.abs(t.playbackRate-1)<0.01)t.playbackRate=cfg.speed;}}catch(_){}},true);" +
        "window.addEventListener('visibilitychange',function(e){try{var cfg=window.__meruMediaCfg;if(!cfg||!cfg.bgAudio)return;var hasPlaying=false;document.querySelectorAll('video,audio').forEach(function(m){if(!m.paused&&!m.ended)hasPlaying=true;});if(hasPlaying&&document.hidden){e.stopImmediatePropagation();}}catch(_){}},true);" +
        "}catch(_){}})(" + JSON.stringify(cfg) + ");";
      (document.documentElement || document.head || document).appendChild(script);
      script.remove();
    } catch (_) {}
  }

  function applyPlaybackSpeedNow(speed) {
    const safeSpeed = Math.max(0.25, Math.min(4.0, speed || 1.0));
    preferredPlaybackSpeed = safeSpeed;
    try {
      const script = document.createElement("script");
      script.textContent =
        "(function(s){try{" +
        "if(window.__meruMediaCfg)window.__meruMediaCfg.speed=s;" +
        "var els=Array.prototype.slice.call(document.querySelectorAll('video,audio'));" +
        "els.forEach(function(m){try{m.playbackRate=s;}catch(_){}});" +
        "}catch(_){}})(" + safeSpeed + ");";
      (document.documentElement || document.head || document).appendChild(script);
      script.remove();
    } catch (_) {}
  }

  function seekActiveMediaByDelta(deltaSeconds) {
    if (!deltaSeconds || !isFinite(deltaSeconds)) return;
    try {
      const script = document.createElement("script");
      script.textContent =
        "(function(d){try{" +
        "var vids=Array.prototype.slice.call(document.querySelectorAll('video'));" +
        "var target=document.fullscreenElement&&(document.fullscreenElement.tagName==='VIDEO'?document.fullscreenElement:document.fullscreenElement.querySelector('video'))||vids.find(function(v){return !v.paused&&!v.ended;})||vids[0];" +
        "if(target&&isFinite(target.currentTime)){" +
        "var dur=isFinite(target.duration)&&target.duration>0?target.duration:Number.MAX_SAFE_INTEGER;" +
        "target.currentTime=Math.max(0,Math.min(dur,target.currentTime+d));" +
        "}" +
        "}catch(_){}})(" + deltaSeconds + ");";
      (document.documentElement || document.head || document).appendChild(script);
      script.remove();
    } catch (_) {}
  }

  let mediaScanTimer = null;
  let pwaScanTimer = null;
  let mediaObserver = null;

  function scheduleMediaScan() {
    if (!autoDetectStreams || document.hidden || mediaScanTimer !== null) return;
    mediaScanTimer = setTimeout(() => {
      mediaScanTimer = null;
      if (autoDetectStreams && !document.hidden) {
        scanMedia(false);
      }
    }, 1500);
  }

  connectNative();
  hookConsole();

  document.addEventListener("DOMContentLoaded", () => {
    if (autoDetectStreams) {
      scanMedia(false);
    }
    detectPwaManifest();
    pwaScanTimer = setTimeout(() => {
      pwaScanTimer = null;
      if (!document.hidden) detectPwaManifest();
    }, 1400);
    mediaObserver = new MutationObserver(() => scheduleMediaScan());
    if (document.documentElement) {
      mediaObserver.observe(document.documentElement, { childList: true, subtree: true });
    }
  });

  window.addEventListener("pagehide", () => {
    if (mediaScanTimer !== null) {
      clearTimeout(mediaScanTimer);
      mediaScanTimer = null;
    }
    if (pwaScanTimer !== null) {
      clearTimeout(pwaScanTimer);
      pwaScanTimer = null;
    }
    if (mediaObserver) {
      mediaObserver.disconnect();
      mediaObserver = null;
    }
  });
})();
