(() => {
  const pushClientLog = (level, message) => {
    try {
      const raw = localStorage.getItem("vehiwallet_client_logs");
      const arr = raw ? JSON.parse(raw) : [];
      arr.push({
        level,
        message: String(message || "").slice(0, 1200),
        page: window.location.pathname.split("/").pop() || "unknown",
        at: new Date().toISOString()
      });
      localStorage.setItem("vehiwallet_client_logs", JSON.stringify(arr.slice(-50)));
    } catch {
      // ignore storage failures
    }
  };

  const queueCrashReport = (message) => {
    try {
      const raw = localStorage.getItem("vehiwallet_pending_crash_reports");
      const arr = raw ? JSON.parse(raw) : [];
      arr.push({
        message: String(message || "Unknown app error").slice(0, 1200),
        page: window.location.pathname.split("/").pop() || "unknown",
        reportedAt: new Date().toISOString(),
        severity: "critical"
      });
      localStorage.setItem("vehiwallet_pending_crash_reports", JSON.stringify(arr.slice(-25)));
    } catch {
      // ignore storage failures
    }
  };

  const originalWarn = console.warn.bind(console);
  const originalError = console.error.bind(console);
  console.warn = (...args) => {
    pushClientLog("warn", args.map((x) => String(x)).join(" "));
    originalWarn(...args);
  };
  console.error = (...args) => {
    const msg = args.map((x) => String(x)).join(" ");
    pushClientLog("error", msg);
    queueCrashReport(msg);
    originalError(...args);
  };

  window.addEventListener("error", (event) => {
    if (!event?.message) return;
    pushClientLog("error", event.message);
    queueCrashReport(event.message);
  });
  window.addEventListener("unhandledrejection", (event) => {
    const reason = event?.reason;
    const msg = reason?.message || reason || "Unhandled promise rejection";
    pushClientLog("error", msg);
    queueCrashReport(msg);
  });

  const bootNativeShell = () => {
    const cap = window.Capacitor;
    const isNative = Boolean(cap?.isNativePlatform?.());
    if (!isNative) return;
    document.documentElement.classList.add("native-app-shell");

    const disableAnalyticsInNative = () => {
      const analyticsSelectors = [
        'a[href="analytics.html"]',
        '[data-route="analytics"]'
      ];
      analyticsSelectors.forEach((selector) => {
        document.querySelectorAll(selector).forEach((el) => {
          el.style.display = "none";
        });
      });

      document.querySelectorAll("button, a").forEach((el) => {
        const txt = (el.textContent || "").trim().toLowerCase();
        if (txt.includes("analytics")) {
          el.style.display = "none";
        }
      });

      if (window.location.pathname.endsWith("/analytics.html") || window.location.pathname.endsWith("\\analytics.html")) {
        window.location.replace("web_page.html");
      }
    };

    if (document.readyState === "loading") {
      document.addEventListener("DOMContentLoaded", disableAnalyticsInNative);
    } else {
      disableAnalyticsInNative();
    }

    const statusBar = cap?.Plugins?.StatusBar;
    const splash = cap?.Plugins?.SplashScreen;
    const geolocation = cap?.Plugins?.Geolocation;
    if (!statusBar || !splash) {
      setTimeout(bootNativeShell, 120);
      return;
    }

    const applyStatusBar = () => {
      statusBar.setOverlaysWebView({ overlay: false }).catch(() => {});
      statusBar.setStyle({ style: "DARK" }).catch(() => {});
    };

    applyStatusBar();
    window.addEventListener("focus", applyStatusBar);
    document.addEventListener("visibilitychange", () => {
      if (!document.hidden) applyStatusBar();
    });

    window.addEventListener("load", () => {
      applyStatusBar();
      geolocation?.requestPermissions?.().catch(() => {});
      setTimeout(() => {
        splash.hide().catch(() => {});
      }, 2000);
    });
  };

  bootNativeShell();
})();
