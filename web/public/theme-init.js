// Paint the saved theme before the app loads, so a dark choice never flashes white.
// A separate file (not an inline <script>) so the Content-Security-Policy can forbid inline scripts.
try {
  var saved = localStorage.getItem('baby-tracker.theme');
  if (saved === 'light' || saved === 'dark') document.documentElement.setAttribute('data-theme', saved);
} catch (e) {}
