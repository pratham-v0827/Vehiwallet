(() => {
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
      setTimeout(() => {
        splash.hide().catch(() => {});
      }, 2000);
    });
  };

  bootNativeShell();
})();
