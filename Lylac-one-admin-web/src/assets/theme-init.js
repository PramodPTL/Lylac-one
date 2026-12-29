// Runs before the styles load, so the saved theme is there on the first paint. The key is the one of
// ThemeService. An unknown value matches no block of _tokens.scss: the light theme shows.
(function () {
  try {
    var theme = localStorage.getItem('lylac-admin-theme');
    if (theme) {
      document.documentElement.setAttribute('data-theme', theme);
    }
  } catch (e) {
    // storage is blocked: the light theme
  }
})();
