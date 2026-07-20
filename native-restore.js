// Native integration shim (1 of 2).
//
// Runs before the app's own script. On Android, if localStorage looks empty
// (fresh install, or the WebView wiped its Local Storage database — the
// exact "data lost on Android WebViews" scenario this exists for) but a
// durable backup snapshot exists in Capacitor Preferences (backed by
// SharedPreferences, which survives WebView storage clears), this restores
// it into localStorage and reloads once so the app boots with real data.
//
// This file only reads/writes localStorage and Capacitor Preferences. It
// never touches app-specific state and does not know anything about the
// app's own logic.
(function () {
  "use strict";

  function isNativePlatform() {
    return !!(window.Capacitor && typeof window.Capacitor.isNativePlatform === "function" && window.Capacitor.isNativePlatform());
  }

  if (!isNativePlatform()) return;

  var RELOAD_GUARD_KEY = "__ns_restore_attempted";
  var SNAPSHOT_KEY = "__ns_backup_snapshot";

  var alreadyAttempted = false;
  try { alreadyAttempted = sessionStorage.getItem(RELOAD_GUARD_KEY) === "1"; } catch (e) {}
  if (alreadyAttempted) return;

  var hasLocalData = false;
  try { hasLocalData = localStorage.length > 0; } catch (e) {}
  if (hasLocalData) return;

  var Preferences = window.Capacitor.Plugins && window.Capacitor.Plugins.Preferences;
  if (!Preferences) return;

  try { sessionStorage.setItem(RELOAD_GUARD_KEY, "1"); } catch (e) {}

  Preferences.get({ key: SNAPSHOT_KEY })
    .then(function (result) {
      if (!result || !result.value) return;
      var data = JSON.parse(result.value);
      var restoredAny = false;
      Object.keys(data).forEach(function (k) {
        try { localStorage.setItem(k, data[k]); restoredAny = true; } catch (e) {}
      });
      if (restoredAny) location.reload();
    })
    .catch(function () {});
})();
