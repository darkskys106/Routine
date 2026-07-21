// Native integration shim (1 of 2).
//
// Runs before the app's own script. On Android, if BOTH the app's storage
// backends look empty (fresh install, or the WebView/app storage got wiped
// -- the exact "data lost on Android" scenario this exists for) but a
// durable backup snapshot exists in Capacitor Preferences (backed by
// SharedPreferences, which survives WebView storage clears), this restores
// it and reloads once so the app boots with real data.
//
// The app's real data lives in the native SQLite-backed Database plugin,
// with localStorage now holding only incidental keys (sound mode, migration
// flag) -- so both stores are checked before deciding this is actually a
// wipe, and the snapshot is replayed back into whichever store each key
// came from. Snapshots written before this file knew about Database are a
// flat { key: value } localStorage dump with no "ls"/"db" split; those are
// still handled correctly for backward compatibility.
//
// This file only reads/writes localStorage, the Database plugin and
// Capacitor Preferences. It never touches app-specific state and does not
// know anything about the app's own logic.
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

  var Preferences = window.Capacitor.Plugins && window.Capacitor.Plugins.Preferences;
  if (!Preferences) return;

  var Database = window.Capacitor.Plugins && window.Capacitor.Plugins.Database;

  var hasLocalData = false;
  try { hasLocalData = localStorage.length > 0; } catch (e) {}

  var hasDbDataPromise = Database
    ? Database.getAllKeys()
        .then(function (res) { return !!(res && res.keys && res.keys.length); })
        .catch(function () { return false; })
    : Promise.resolve(false);

  hasDbDataPromise.then(function (hasDbData) {
    // Only restore when both stores are empty -- if either already has
    // data, this is a normal boot, not a wipe.
    if (hasLocalData || hasDbData) return;

    try { sessionStorage.setItem(RELOAD_GUARD_KEY, "1"); } catch (e) {}

    Preferences.get({ key: SNAPSHOT_KEY })
      .then(function (result) {
        if (!result || !result.value) return;
        var snap = JSON.parse(result.value);
        // Pre-SQLite snapshots were a flat localStorage dump with no "ls"/
        // "db" split -- treat those as the "ls" bucket.
        var lsData = snap.ls || (snap.db ? {} : snap);
        var dbData = snap.db || {};
        var restoredAny = false;

        Object.keys(lsData).forEach(function (k) {
          try { localStorage.setItem(k, lsData[k]); restoredAny = true; } catch (e) {}
        });

        var dbRestore = Database
          ? Promise.all(
              Object.keys(dbData).map(function (k) {
                return Database.set({ key: k, value: dbData[k] })
                  .then(function () { restoredAny = true; })
                  .catch(function () {});
              })
            )
          : Promise.resolve();

        dbRestore.then(function () {
          if (restoredAny) location.reload();
        });
      })
      .catch(function () {});
  });
})();
