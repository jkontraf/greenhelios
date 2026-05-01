(() => {
  'use strict';

  var STORAGE_KEY = 'gh-theme';

  function isDarkDom() {
    return document.documentElement.getAttribute('data-theme') === 'dark';
  }

  function persist(dark) {
    try {
      if (dark) {
        document.documentElement.setAttribute('data-theme', 'dark');
        document.documentElement.setAttribute('data-bs-theme', 'dark');
        localStorage.setItem(STORAGE_KEY, 'dark');
      } else {
        document.documentElement.removeAttribute('data-theme');
        document.documentElement.setAttribute('data-bs-theme', 'light');
        localStorage.setItem(STORAGE_KEY, 'light');
      }
    } catch (e) {}

    window.dispatchEvent(
      new CustomEvent('gh-theme-change', {
        detail: { dark: dark },
      }),
    );

    syncUi();
  }

  /** Update bar chart grids/ticks that were created before the theme flipped (Chart.js v3+). */
  function patchBarChartColors(canvasId, lightGrid) {
    if (typeof window.Chart === 'undefined') return;
    var el = document.getElementById(canvasId);
    if (!el) return;
    var chart = window.Chart.getChart && window.Chart.getChart(el);
    if (!chart || !chart.options || !chart.options.scales) return;

    var darkNow = document.documentElement.getAttribute('data-theme') === 'dark';
    var grid = darkNow ? 'rgba(255,255,255,.06)' : lightGrid;
    var tickColor = '#94a3b8';

    ['x', 'y'].forEach(function (axis) {
      var sc = chart.options.scales[axis];
      if (!sc) return;
      if (!sc.grid) sc.grid = {};
      if (!sc.ticks) sc.ticks = {};
      if (sc.grid.display !== false) {
        sc.grid.color = grid;
      }
      sc.ticks.color = tickColor;
    });
    chart.update('none');
  }

  function onThemeChangeCharts() {
    patchBarChartColors('financialChart', '#e8edf5');
    patchBarChartColors('reportsDailyChart', '#eef1f6');
  }

  function syncUi() {
    if (!window.GreenHeliosTheme) return;
    window.GreenHeliosTheme.syncButton(document.getElementById('topbarThemeToggle'));
    window.GreenHeliosTheme.syncButton(document.getElementById('authThemeToggle'));
  }

  if (!window.GreenHeliosTheme) {
    window.GreenHeliosTheme = {
      isDark: isDarkDom,

      applyDark: function (dark) {
        persist(!!dark);
      },

      toggle: function () {
        window.GreenHeliosTheme.applyDark(!isDarkDom());
      },

      syncButton: function (btn) {
        if (!btn) return;
        var darkLbl = btn.getAttribute('data-label-dark');
        var lightLbl = btn.getAttribute('data-label-light');
        var lblDark = darkLbl != null ? darkLbl : 'Theme';
        var lblLight = lightLbl != null ? lightLbl : 'Theme';

        var dark = isDarkDom();
        btn.setAttribute('aria-pressed', dark ? 'true' : 'false');
        btn.setAttribute('aria-label', dark ? lblDark : lblLight);
      },

      bind: function () {
        ;['topbarThemeToggle', 'authThemeToggle'].forEach(function (id) {
          var btn = document.getElementById(id);
          if (!btn || btn.dataset.ghThemeBound === 'true') return;
          btn.dataset.ghThemeBound = 'true';
          btn.addEventListener('click', function (e) {
            e.preventDefault();
            e.stopPropagation();
            window.GreenHeliosTheme.toggle();
          });
        });
        syncUi();
      },
    };

    if (!window.__ghChartThemeListener) {
      window.__ghChartThemeListener = true;
      document.addEventListener('gh-theme-change', onThemeChangeCharts);
    }
  }

  function bindWhenReady() {
    if (!window.GreenHeliosTheme) return;
    window.GreenHeliosTheme.bind();
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', bindWhenReady, { once: true });
  } else {
    bindWhenReady();
  }
})();
