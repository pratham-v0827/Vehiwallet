(() => {
  const cap = window.Capacitor;
  const isNative = Boolean(cap?.isNativePlatform?.());
  if (!isNative) return;

  const statusBar = cap?.Plugins?.StatusBar;
  if (!statusBar) return;

  statusBar.setOverlaysWebView({ overlay: false }).catch(() => {});
  statusBar.setStyle({ style: "DARK" }).catch(() => {});
})();
