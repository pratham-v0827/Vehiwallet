(() => {
  const bootNativeShell = () => {
    const cap = window.Capacitor;
    const isNative = Boolean(cap?.isNativePlatform?.());
    if (!isNative) return;
    document.documentElement.classList.add("native-app-shell");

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
