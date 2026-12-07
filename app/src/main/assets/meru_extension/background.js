(function () {
  let privacyPort = null;
  let registeredGuardScript = null;

  function buildMainWorldGuardCode(cfg) {
    const serialized = JSON.stringify({
      disableWebGl: Boolean(cfg.disableWebGl),
      canvasProtection: Boolean(cfg.canvasProtection),
      timingApiProtection: Boolean(cfg.timingApiProtection),
      hideTimezone: Boolean(cfg.hideTimezone),
      disableWebRtc: Boolean(cfg.disableWebRtc)
    });

    // Executed synchronously in content script at document_start; injects main-world shim
    // directly into the page so API overrides take effect before any website JS executes.
    return `(function(){
      try {
        var cfg = ${serialized};
        var pageCode = '(' + function(c) {
          try {
            window.__meruPrivacyCfg = c;
            if (window.__meruPrivacyInstalled) return;
            window.__meruPrivacyInstalled = true;

            var sessionNoiseSeed = Math.floor(Math.random() * 2147483647) || 1337;
            function meruRand(n) {
              var x = Math.sin(sessionNoiseSeed + n) * 10000;
              return x - Math.floor(x);
            }

            // 1. Disable WebGL (HTMLCanvasElement & OffscreenCanvas)
            var origGetContext = HTMLCanvasElement.prototype.getContext;
            if (typeof origGetContext === 'function') {
              HTMLCanvasElement.prototype.getContext = function(type) {
                var active = window.__meruPrivacyCfg;
                if (active && active.disableWebGl && typeof type === 'string') {
                  var lower = type.toLowerCase();
                  if (lower === 'webgl' || lower === 'webgl2' || lower === 'experimental-webgl' || lower === 'webgl2-compute') {
                    return null;
                  }
                }
                return origGetContext.apply(this, arguments);
              };
            }
            if (typeof OffscreenCanvas !== 'undefined' && OffscreenCanvas.prototype && typeof OffscreenCanvas.prototype.getContext === 'function') {
              var origOffscreenCtx = OffscreenCanvas.prototype.getContext;
              OffscreenCanvas.prototype.getContext = function(type) {
                var active = window.__meruPrivacyCfg;
                if (active && active.disableWebGl && typeof type === 'string') {
                  var lower = type.toLowerCase();
                  if (lower === 'webgl' || lower === 'webgl2' || lower === 'experimental-webgl' || lower === 'webgl2-compute') {
                    return null;
                  }
                }
                return origOffscreenCtx.apply(this, arguments);
              };
            }

            // 2. Canvas Protection (subtle deterministic per-session pixel noise on readbacks)
            function perturbPixels(data) {
              if (!data || data.length < 4) return;
              var pixelCount = Math.floor(data.length / 4);
              var step = Math.max(1, Math.floor(pixelCount / 16));
              for (var i = 0; i < pixelCount; i += step) {
                var idx = i * 4;
                if (data[idx + 3] === 0) continue;
                var delta = meruRand(i + 1) > 0.5 ? 1 : -1;
                var v = data[idx] + delta;
                data[idx] = v < 0 ? 1 : (v > 255 ? 254 : v);
              }
            }

            var origGetImageData = CanvasRenderingContext2D.prototype.getImageData;
            if (typeof origGetImageData === 'function') {
              CanvasRenderingContext2D.prototype.getImageData = function() {
                var imgData = origGetImageData.apply(this, arguments);
                var active = window.__meruPrivacyCfg;
                if (active && active.canvasProtection && imgData && imgData.data) {
                  try { perturbPixels(imgData.data); } catch (_) {}
                }
                return imgData;
              };
            }

            function cloneWithNoise(canvas) {
              var w = canvas.width, h = canvas.height;
              if (!w || !h) return canvas;
              var copy = document.createElement('canvas');
              copy.width = w;
              copy.height = h;
              var ctx = origGetContext.call(copy, '2d');
              if (!ctx) return canvas;
              ctx.drawImage(canvas, 0, 0);
              var img = origGetImageData.call(ctx, 0, 0, w, h);
              perturbPixels(img.data);
              ctx.putImageData(img, 0, 0);
              return copy;
            }

            var origToDataURL = HTMLCanvasElement.prototype.toDataURL;
            if (typeof origToDataURL === 'function') {
              HTMLCanvasElement.prototype.toDataURL = function() {
                var active = window.__meruPrivacyCfg;
                if (active && active.canvasProtection) {
                  try {
                    return origToDataURL.apply(cloneWithNoise(this), arguments);
                  } catch (_) {}
                }
                return origToDataURL.apply(this, arguments);
              };
            }

            var origToBlob = HTMLCanvasElement.prototype.toBlob;
            if (typeof origToBlob === 'function') {
              HTMLCanvasElement.prototype.toBlob = function() {
                var active = window.__meruPrivacyCfg;
                if (active && active.canvasProtection) {
                  try {
                    return origToBlob.apply(cloneWithNoise(this), arguments);
                  } catch (_) {}
                }
                return origToBlob.apply(this, arguments);
              };
            }

            // 3. Timing API Protection (coarsen high-res timers to 10ms buckets)
            if (window.performance && typeof performance.now === 'function') {
              var origPerfNow = performance.now.bind(performance);
              performance.now = function() {
                var t = origPerfNow();
                var active = window.__meruPrivacyCfg;
                if (active && active.timingApiProtection) {
                  return Math.floor(t / 10) * 10;
                }
                return t;
              };
            }
            var origDateNow = Date.now;
            Date.now = function() {
              var t = origDateNow();
              var active = window.__meruPrivacyCfg;
              if (active && active.timingApiProtection) {
                return Math.floor(t / 10) * 10;
              }
              return t;
            };

            // 4. Hide Timezone (spoof browser timezone to UTC)
            var origTzOffset = Date.prototype.getTimezoneOffset;
            Date.prototype.getTimezoneOffset = function() {
              var active = window.__meruPrivacyCfg;
              if (active && active.hideTimezone) return 0;
              return origTzOffset.apply(this, arguments);
            };
            if (typeof Intl !== 'undefined' && Intl.DateTimeFormat && Intl.DateTimeFormat.prototype) {
              var origResolved = Intl.DateTimeFormat.prototype.resolvedOptions;
              Intl.DateTimeFormat.prototype.resolvedOptions = function() {
                var opts = origResolved.apply(this, arguments);
                var active = window.__meruPrivacyCfg;
                if (active && active.hideTimezone && opts && typeof opts === 'object') {
                  try { opts.timeZone = 'UTC'; } catch (_) {}
                }
                return opts;
              };
            }

            // 5. Disable WebRTC (belt-and-suspenders guard alongside Gecko media.peerconnection.enabled)
            function blockRtcFactory(origCtor) {
              return function MeruBlockedRTCPeerConnection() {
                var active = window.__meruPrivacyCfg;
                if (active && active.disableWebRtc) {
                  throw new DOMException('WebRTC is disabled by Meru Network Hardening', 'NotAllowedError');
                }
                if (typeof origCtor === 'function') {
                  return new (Function.prototype.bind.apply(origCtor, [null].concat(Array.prototype.slice.call(arguments))))();
                }
                throw new TypeError('RTCPeerConnection is unavailable');
              };
            }
            ['RTCPeerConnection', 'webkitRTCPeerConnection', 'mozRTCPeerConnection'].forEach(function(prop) {
              if (prop in window && typeof window[prop] === 'function') {
                var orig = window[prop];
                try {
                  var wrapped = blockRtcFactory(orig);
                  wrapped.prototype = orig.prototype;
                  Object.defineProperty(window, prop, {
                    configurable: true,
                    writable: true,
                    value: wrapped
                  });
                } catch (_) {}
              }
            });
          } catch (_) {}
        }.toString() + ')(' + JSON.stringify(cfg) + ');';

        var s = document.createElement('script');
        s.textContent = pageCode;
        (document.documentElement || document.head || document).appendChild(s);
        s.remove();
      } catch (_) {}
    })();`;
  }

  async function applyPrivacyEngineConfig(cfg) {
    if (!cfg || typeof cfg !== "object") return;

    // 1. Live Gecko browser.privacy API for WebRTC (and IP handling policy)
    try {
      if (browser.privacy && browser.privacy.network) {
        if (browser.privacy.network.peerConnectionEnabled) {
          await browser.privacy.network.peerConnectionEnabled.set({
            value: !Boolean(cfg.disableWebRtc)
          });
        }
        if (browser.privacy.network.webRTCIPHandlingPolicy) {
          await browser.privacy.network.webRTCIPHandlingPolicy.set({
            value: cfg.disableWebRtc ? "disable_non_proxied_udp" : "default"
          });
        }
      }
    } catch (_) {}

    // 2. Register or clear dynamic document_start content script for immediate page-level protection
    try {
      if (registeredGuardScript) {
        await registeredGuardScript.unregister();
        registeredGuardScript = null;
      }
      const anyActive = Boolean(
        cfg.disableWebGl ||
        cfg.canvasProtection ||
        cfg.timingApiProtection ||
        cfg.hideTimezone ||
        cfg.disableWebRtc
      );
      if (anyActive && browser.contentScripts && typeof browser.contentScripts.register === "function") {
        registeredGuardScript = await browser.contentScripts.register({
          matches: ["<all_urls>"],
          runAt: "document_start",
          allFrames: true,
          js: [{ code: buildMainWorldGuardCode(cfg) }]
        });
      }
    } catch (_) {}

    // 3. Live GeckoView Proxy Routing (Custom HTTP/HTTPS/SOCKS5, Tor SOCKS5, or Direct teardown)
    applyProxyRoutingConfig(cfg.proxy || null);
  }

  let activeProxyCfg = null;
  let proxyListenerRegistered = false;
  let proxyAuthListenerRegistered = false;
  const proxyAuthAttempts = new Map();

  function isLoopbackHost(urlStr) {
    try {
      const u = new URL(urlStr);
      const h = (u.hostname || "").toLowerCase();
      return h === "localhost" || h === "127.0.0.1" || h === "::1" || h === "[::1]";
    } catch (_) {
      return false;
    }
  }

  function handleProxyRequest(requestInfo) {
    const p = activeProxyCfg;
    if (!p || !p.enabled || !p.host || !p.port) {
      return { type: "direct" };
    }
    if (requestInfo && requestInfo.url && isLoopbackHost(requestInfo.url)) {
      return { type: "direct" };
    }
    const info = {
      type: p.geckoType || "socks",
      host: p.host,
      port: Number(p.port)
    };
    if (info.type === "socks") {
      info.proxyDNS = Boolean(p.proxyDns);
      if (p.username) {
        info.username = p.username;
        info.password = p.password || "";
      }
    }
    return info;
  }

  function handleProxyAuthRequired(details) {
    const p = activeProxyCfg;
    if (!details || !details.isProxy || !p || !p.enabled || !p.username) {
      return {};
    }
    const reqId = details.requestId || "";
    const count = proxyAuthAttempts.get(reqId) || 0;
    if (count >= 2) {
      proxyAuthAttempts.delete(reqId);
      return { cancel: true };
    }
    proxyAuthAttempts.set(reqId, count + 1);
    if (proxyAuthAttempts.size > 64) {
      const firstKey = proxyAuthAttempts.keys().next().value;
      if (firstKey !== undefined) proxyAuthAttempts.delete(firstKey);
    }
    return {
      authCredentials: {
        username: p.username,
        password: p.password || ""
      }
    };
  }

  function applyProxyRoutingConfig(proxyCfg) {
    const enabled = Boolean(
      proxyCfg &&
      proxyCfg.enabled &&
      typeof proxyCfg.host === "string" &&
      proxyCfg.host.trim().length > 0 &&
      Number(proxyCfg.port) >= 1 &&
      Number(proxyCfg.port) <= 65535
    );

    activeProxyCfg = enabled
      ? {
          enabled: true,
          geckoType: proxyCfg.geckoType || "socks",
          host: proxyCfg.host.trim(),
          port: Number(proxyCfg.port),
          username: typeof proxyCfg.username === "string" ? proxyCfg.username : "",
          password: typeof proxyCfg.password === "string" ? proxyCfg.password : "",
          proxyDns: Boolean(proxyCfg.proxyDns)
        }
      : null;

    proxyAuthAttempts.clear();

    try {
      if (browser.proxy && browser.proxy.onRequest) {
        if (enabled && !proxyListenerRegistered) {
          browser.proxy.onRequest.addListener(handleProxyRequest, { urls: ["<all_urls>"] });
          proxyListenerRegistered = true;
        } else if (!enabled && proxyListenerRegistered) {
          browser.proxy.onRequest.removeListener(handleProxyRequest);
          proxyListenerRegistered = false;
        }
      }
    } catch (_) {}

    try {
      if (browser.webRequest && browser.webRequest.onAuthRequired) {
        const needsHttpAuth = enabled && activeProxyCfg.geckoType !== "socks" && activeProxyCfg.username.length > 0;
        if (needsHttpAuth && !proxyAuthListenerRegistered) {
          browser.webRequest.onAuthRequired.addListener(
            handleProxyAuthRequired,
            { urls: ["<all_urls>"] },
            ["blocking"]
          );
          proxyAuthListenerRegistered = true;
        } else if (!needsHttpAuth && proxyAuthListenerRegistered) {
          browser.webRequest.onAuthRequired.removeListener(handleProxyAuthRequired);
          proxyAuthListenerRegistered = false;
        }
      }
    } catch (_) {}

    try {
      if (browser.proxy && browser.proxy.settings) {
        if (!enabled && typeof browser.proxy.settings.clear === "function") {
          browser.proxy.settings.clear({});
        } else if (enabled && typeof browser.proxy.settings.set === "function") {
          browser.proxy.settings.set({
            value: {
              proxyType: "none",
              proxyDNS: Boolean(activeProxyCfg.proxyDns)
            }
          });
        }
      }
    } catch (_) {}
  }

  function connectPrivacyNative() {
    try {
      privacyPort = browser.runtime.connectNative("meruPrivacy");
      privacyPort.onMessage.addListener((msg) => {
        if (!msg || typeof msg !== "object") return;
        if (msg.type === "sync_privacy_engine") {
          applyPrivacyEngineConfig(msg);
        }
      });
      privacyPort.onDisconnect.addListener(() => {
        privacyPort = null;
      });
      privacyPort.postMessage({ type: "privacy_bg_ready" });
    } catch (_) {
      privacyPort = null;
    }
  }

  connectPrivacyNative();
})();
