/**
 * Responsive dashboard shell — mobile/tablet sidebar drawer (< lg / 1024px).
 * Toggles html.gh-drawer-open (backdrop + sidebar translate). Escape, backdrop tap,
 * link navigation, or resize ≥1024px closes the drawer and restores scroll.
 */
(function () {
    "use strict";

    function closeDrawer(reason) {
        var root = document.documentElement;
        if (!root.classList.contains("gh-drawer-open")) return;
        root.classList.remove("gh-drawer-open");
        document.body.style.overflow = "";
        var toggle = document.getElementById("mobileNavToggle");
        if (toggle) toggle.setAttribute("aria-expanded", "false");
        var bd = document.getElementById("appSidebarBackdrop");
        if (bd) bd.setAttribute("aria-hidden", "true");
        if (reason === "backdrop" || reason === "escape") {
            var t = document.getElementById("mobileNavToggle");
            if (t) t.focus();
        }
    }

    function openDrawer() {
        document.documentElement.classList.add("gh-drawer-open");
        document.body.style.overflow = "hidden";
        var toggle = document.getElementById("mobileNavToggle");
        if (toggle) toggle.setAttribute("aria-expanded", "true");
        var bd = document.getElementById("appSidebarBackdrop");
        if (bd) bd.setAttribute("aria-hidden", "false");
    }

    function isDesktopNav() {
        return window.matchMedia("(min-width: 1024px)").matches;
    }

    function init() {
        if (!document.querySelector(".app-shell")) return;

        var toggle = document.getElementById("mobileNavToggle");
        var bd = document.getElementById("appSidebarBackdrop");
        var sidebar = document.getElementById("appSidebar");
        if (!toggle || !bd || !sidebar) return;

        toggle.addEventListener("click", function (e) {
            e.preventDefault();
            if (isDesktopNav()) return;
            if (document.documentElement.classList.contains("gh-drawer-open")) {
                closeDrawer("toggle");
            } else {
                openDrawer();
            }
        });

        bd.addEventListener("click", function () {
            closeDrawer("backdrop");
        });

        document.addEventListener("keydown", function (e) {
            if (e.key === "Escape" && document.documentElement.classList.contains("gh-drawer-open")) {
                closeDrawer("escape");
            }
        });

        sidebar.addEventListener("click", function (e) {
            var link = e.target.closest("a[href]");
            if (link && sidebar.contains(link)) {
                closeDrawer("nav");
            }
        });

        window.addEventListener("resize", function () {
            if (isDesktopNav()) closeDrawer("resize");
        });
    }

    if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", init);
    } else {
        init();
    }
})();
