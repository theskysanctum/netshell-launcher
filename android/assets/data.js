(function (NS) {
  'use strict';

  var PHONE2NET_PACKAGE = 'com.example.usbnetworkadapter';
  var NETCONNECT_PACKAGE = 'com.netshell.netconnect';

  NS.state = {
    palette: NS.DEFAULT_PALETTE,
    apps: [],
    pinned: [],
    phone2netInstalled: false,
    netconnectInstalled: false,
    is24Hour: false,
    modal: null,
    pickerChecked: new Set()
  };
  NS.els = {};

  NS.$ = function (id) {
    return document.getElementById(id);
  };

  NS.bridge = function () {
    return window.NetShell || null;
  };

  NS.refreshData = function () {
    var state = NS.state;
    var api = NS.bridge();
    if (!api) {
      return;
    }

    var apps = [];
    try {
      apps = JSON.parse(api.getApps() || '[]');
    } catch (error) {
      apps = [];
    }
    if (!Array.isArray(apps)) {
      apps = [];
    }
    state.apps = apps.filter(function (app) {
      return app && typeof app.key === 'string' && typeof app.label === 'string';
    });

    var savedPinned = [];
    try {
      savedPinned = JSON.parse(api.getPinned() || '[]');
    } catch (error) {
      savedPinned = [];
    }
    if (!Array.isArray(savedPinned)) {
      savedPinned = [];
    }

    var byKey = {};
    state.apps.forEach(function (app) {
      byKey[app.key] = app;
    });
    var clean = [];
    savedPinned.forEach(function (key) {
      if (byKey[key] && clean.indexOf(key) === -1) {
        clean.push(key);
      }
    });
    if (clean.length !== savedPinned.length) {
      api.setPinned(clean.join('\n'));
    }
    state.pinned = clean;

    try {
      state.phone2netInstalled = !!api.isInstalled(PHONE2NET_PACKAGE);
    } catch (error) {
      state.phone2netInstalled = false;
    }
    try {
      state.netconnectInstalled = !!api.isInstalled(NETCONNECT_PACKAGE);
    } catch (error) {
      state.netconnectInstalled = false;
    }

    var savedPalette = '';
    try {
      savedPalette = api.getPalette() || '';
    } catch (error) {
      savedPalette = '';
    }
    if (/^#[0-9a-fA-F]{6}$/.test(savedPalette)) {
      state.palette = savedPalette.toLowerCase();
    } else {
      state.palette = NS.DEFAULT_PALETTE;
    }
  };

  NS.updateClock = function () {
    var now = new Date();
    var minutes = String(now.getMinutes()).padStart(2, '0');
    var hours = now.getHours();
    var time;
    if (NS.state.is24Hour) {
      time = String(hours).padStart(2, '0') + ':' + minutes;
    } else {
      time = (hours % 12 || 12) + ':' + minutes;
    }
    NS.els.clock.textContent = time;
    try {
      NS.els.date.textContent = new Intl.DateTimeFormat(undefined, {
        weekday: 'long',
        year: 'numeric',
        month: 'long',
        day: 'numeric'
      }).format(now);
    } catch (error) {
      NS.els.date.textContent = now.toLocaleDateString();
    }
  };

  function refreshAndRender() {
    NS.refreshData();
    NS.applyTheme(NS.state.palette, NS.els.backdrop);
    NS.renderTiles();
    NS.renderApps();
    NS.updateClock();
  }

  window.netshellOnResume = function () {
    refreshAndRender();
  };

  window.netshellHandleBack = function () {
    if (NS.state.modal) {
      NS.closeModal();
      return true;
    }
    return false;
  };

  function init() {
    NS.els.backdrop = NS.$('backdrop');
    NS.els.clock = NS.$('clock');
    NS.els.date = NS.$('date');
    NS.els.themeButton = NS.$('themeButton');
    NS.els.phone2netTile = NS.$('phone2netTile');
    NS.els.netconnectTile = NS.$('netconnectTile');
    NS.els.phone2netSubtitle = NS.$('phone2netSubtitle');
    NS.els.netconnectSubtitle = NS.$('netconnectSubtitle');
    NS.els.addAppsButton = NS.$('addAppsButton');
    NS.els.emptyHome = NS.$('emptyHome');
    NS.els.appList = NS.$('appList');
    NS.els.modalRoot = NS.$('modalRoot');

    var api = NS.bridge();
    if (api) {
      try {
        NS.state.is24Hour = !!api.is24Hour();
      } catch (error) {
        NS.state.is24Hour = false;
      }
    }

    NS.bindStatic();
    refreshAndRender();
    setInterval(NS.updateClock, 1000);
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})(window.NS);
