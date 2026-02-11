(() => {
  const cap = window.Capacitor;
  const isNative = Boolean(cap?.isNativePlatform?.());
  if (!isNative) return;

  const statusBar = cap?.Plugins?.StatusBar;
  if (!statusBar) return;

  const applyStatusBar = () => {
    statusBar.setOverlaysWebView({ overlay: false }).catch(() => {});
    statusBar.setStyle({ style: "DARK" }).catch(() => {});
  };

  applyStatusBar();
  window.addEventListener("focus", applyStatusBar);
  document.addEventListener("visibilitychange", () => {
    if (!document.hidden) applyStatusBar();
  });
})();
