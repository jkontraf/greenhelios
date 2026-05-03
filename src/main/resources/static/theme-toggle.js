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

  /** @returns Resolved CSS color string or fallback. */
  function readCssColor(name, fallback) {
    try {
      var v = getComputedStyle(document.documentElement).getPropertyValue(name).trim();
      return v || fallback;
    } catch (e) {
      return fallback;
    }
  }

  /** Keeps Chart.js scales + tooltip in sync with GH theme tokens (light/dark). */
  function patchGhChart(canvasId, lightGrid) {
    if (typeof window.Chart === 'undefined') return;
    var el = document.getElementById(canvasId);
    if (!el) return;
    var chart = window.Chart.getChart && window.Chart.getChart(el);
    if (!chart || !chart.options) return;

    var darkNow = document.documentElement.getAttribute('data-theme') === 'dark';
    var tick = darkNow
      ? readCssColor('--gh-ink-soft', '#cbd5e1')
      : readCssColor('--muted-foreground', '#64748b');
    var grid = darkNow ? 'rgba(148, 163, 184, 0.18)' : lightGrid;
    var ttBg = readCssColor('--card', darkNow ? '#1a1d1d' : '#ffffff');
    var ttTitle = readCssColor('--foreground', '#111827');
    var ttBody = darkNow ? readCssColor('--gh-ink-soft', '#cbd5e1') : readCssColor('--muted-foreground', '#64748b');
    var ttBorder = readCssColor('--border-border', '#e5e7eb');

    if (chart.options.scales) {
      ['x', 'y'].forEach(function (axis) {
        var sc = chart.options.scales[axis];
        if (!sc) return;
        if (!sc.grid) sc.grid = {};
        if (!sc.ticks) sc.ticks = {};
        if (sc.grid.display !== false) sc.grid.color = grid;
        sc.ticks.color = tick;
      });
    }

    if (!chart.options.plugins) chart.options.plugins = {};
    var tt = chart.options.plugins.tooltip = chart.options.plugins.tooltip || {};
    tt.backgroundColor = ttBg;
    tt.titleColor = ttTitle;
    tt.bodyColor = ttBody;
    tt.borderColor = ttBorder;
    tt.borderWidth = 1;

    chart.update('none');
  }

  function onThemeChangeCharts() {
    patchGhChart('financialChart', '#e8edf5');
    patchGhChart('reportsDailyChart', '#eef1f6');
    patchGhChart('expenseChart', '#e8edf5');
    patchGhChart('reportsExpenseChart', '#eef1f6');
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
