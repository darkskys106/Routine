// Native integration shim (2 of 2).
//
// Loaded after the app's own inline <script>, so every identifier it
// references (requestWakeLock, releaseWakeLock, speak) already exists as a
// global. This file never edits or re-implements app logic — it only
// monkey-patches those three functions to also drive native plugins, plus
// wraps window.localStorage to keep a durable backup in sync. If any of the
// expected globals are missing (e.g. the app script changes shape later)
// each hook just no-ops instead of throwing.
(function () {
  "use strict";

  function isNativePlatform() {
    return !!(window.Capacitor && typeof window.Capacitor.isNativePlatform === "function" && window.Capacitor.isNativePlatform());
  }
  if (!isNativePlatform()) return;

  // The page's viewport meta tag includes viewport-fit=cover, so the
  // WebView renders truly edge-to-edge and expects CSS to consume
  // env(safe-area-inset-*) itself — native View padding has no effect on
  // the WebView's internal layout once that's set. The app's own CSS
  // predates being wrapped in a native shell and never accounted for this,
  // so the fixed bottom nav bar ends up under the system navigation bar.
  // Inject a small stylesheet (not editing the app's own CSS) so it does.
  var safeAreaStyle = document.createElement("style");
  safeAreaStyle.textContent =
    ".bottomNav { padding-bottom: env(safe-area-inset-bottom, 0px); }" +
    ".page { padding-bottom: calc(84px + env(safe-area-inset-bottom, 0px)); }";
  document.head.appendChild(safeAreaStyle);

  var Plugins = window.Capacitor.Plugins || {};
  var Preferences = Plugins.Preferences;
  var LocalNotifications = Plugins.LocalNotifications;
  var ForegroundTimer = Plugins.ForegroundTimer;
  var Database = Plugins.Database;

  // ---------------------------------------------------------------------
  // Durable backup of both storage backends the app uses (Preferences
  // survives WebView storage clears that would otherwise wipe localStorage
  // outright). The app's real data (routines, food/weight/rep logs) now
  // lives in the native SQLite-backed Database plugin, not localStorage --
  // so the snapshot has to cover both, keyed separately ("ls"/"db") so
  // native-restore.js knows which store to replay each key back into.
  // ---------------------------------------------------------------------
  var SNAPSHOT_KEY = "__ns_backup_snapshot";
  if (Preferences) {
    var snapshotHandle = null;
    function snapshotNow() {
      var lsData = {};
      try {
        for (var i = 0; i < localStorage.length; i++) {
          var k = localStorage.key(i);
          lsData[k] = localStorage.getItem(k);
        }
      } catch (e) {}

      var dbDataPromise = Database
        ? Database.getAllKeys()
            .then(function (res) {
              var keys = (res && res.keys) || [];
              return Promise.all(
                keys.map(function (k) {
                  return Database.get({ key: k })
                    .then(function (r) { return [k, r && r.value]; })
                    .catch(function () { return [k, null]; });
                })
              );
            })
            .then(function (pairs) {
              var dbData = {};
              pairs.forEach(function (p) { if (p[1] != null) dbData[p[0]] = p[1]; });
              return dbData;
            })
            .catch(function () { return {}; })
        : Promise.resolve({});

      dbDataPromise.then(function (dbData) {
        try {
          Preferences.set({ key: SNAPSHOT_KEY, value: JSON.stringify({ ls: lsData, db: dbData }) });
        } catch (e) {}
      });
    }
    function scheduleSnapshot() {
      clearTimeout(snapshotHandle);
      snapshotHandle = setTimeout(snapshotNow, 500);
    }
    ["setItem", "removeItem", "clear"].forEach(function (method) {
      var original = localStorage[method];
      if (typeof original !== "function") return;
      localStorage[method] = function () {
        var result = original.apply(localStorage, arguments);
        scheduleSnapshot();
        return result;
      };
    });
    if (Database) {
      ["set", "remove"].forEach(function (method) {
        var original = Database[method];
        if (typeof original !== "function") return;
        Database[method] = function () {
          var result = original.apply(Database, arguments);
          scheduleSnapshot();
          return result;
        };
      });
    }
    // Baseline snapshot on boot, in case nothing gets written this session.
    scheduleSnapshot();
  }

  // ---------------------------------------------------------------------
  // Foreground service, tied to the app's existing wake-lock lifecycle.
  // The app already calls requestWakeLock()/releaseWakeLock() exactly when
  // the workout timer or a schedule is running (and only navigator.wakeLock,
  // which is released by the OS the moment the screen turns off). Wrapping
  // those two calls is enough to start/stop a real foreground service with
  // a partial wake lock, which is what actually keeps the JS timer, audio
  // cues and vibration alive with the screen off.
  // ---------------------------------------------------------------------
  if (ForegroundTimer && typeof window.requestWakeLock === "function") {
    var originalRequestWakeLock = window.requestWakeLock;
    window.requestWakeLock = function () {
      try {
        ForegroundTimer.start({
          title: "Night Shift Routine",
          text: "Timer running — tap to open"
        });
      } catch (e) {}
      return originalRequestWakeLock.apply(this, arguments);
    };
  }
  if (ForegroundTimer && typeof window.releaseWakeLock === "function") {
    var originalReleaseWakeLock = window.releaseWakeLock;
    window.releaseWakeLock = function () {
      try { ForegroundTimer.stop(); } catch (e) {}
      return originalReleaseWakeLock.apply(this, arguments);
    };
  }

  // ---------------------------------------------------------------------
  // Backup audio+vibration cue channel via local notifications. The app
  // already calls speak(text) at every meaningful cue (work/rest/get ready,
  // workout complete, water/routine prompts) alongside its own in-page tone
  // + navigator.vibrate. Wrapping speak() gives a native heads-up
  // notification (with sound + vibration from the notification channel) as
  // a backup for exactly those same moments, without knowing anything about
  // timer internals. Only fires while the app isn't visible, since the
  // in-page audio/vibration already covers the foreground case.
  // ---------------------------------------------------------------------
  var CUE_CHANNEL_ID = "workout_cues";
  var cueNotificationId = 900000;

  if (LocalNotifications) {
    LocalNotifications.createChannel({
      id: CUE_CHANNEL_ID,
      name: "Workout & routine cues",
      description: "Go / rest / next-up / water / routine cues while the screen is off",
      importance: 4,
      visibility: 1,
      vibration: true,
      sound: "default"
    }).catch(function () {});

    LocalNotifications.checkPermissions()
      .then(function (status) {
        if (status.display !== "granted") return LocalNotifications.requestPermissions();
      })
      .catch(function () {});
  }

  if (LocalNotifications && typeof window.speak === "function") {
    var originalSpeak = window.speak;
    window.speak = function (text) {
      var result = originalSpeak.apply(this, arguments);
      if (document.visibilityState !== "visible" && text) {
        try {
          LocalNotifications.schedule({
            notifications: [{
              id: cueNotificationId++,
              title: "Night Shift Routine",
              body: String(text),
              channelId: CUE_CHANNEL_ID
            }]
          });
        } catch (e) {}
      }
      return result;
    };
  }
})();