# GreenHelios — UI Polish Pass
URL ---------->   https://www.medteamproject.eu/login

A real estate web application built with Spring Boot 3.3 + Java 21 + Thymeleaf + Bootstrap 5.
This archive contains the **polished UI layer** on top of the original `test02` codebase.

---

## ✨ What changed in this polish pass

| Area | Before | After |
|---|---|---|
| **Icons** | Unicode symbols | Inline SVG sprite with ~35 Lucide-style icons (`fragments/icons.html`) |
| **Brand logo** | Empty `<div class="brand-mark">` placeholder | Real gradient SVG swirl mark (sidebar **and** login page) |
| **Topbar** | Hardcoded `"Signed In User"` + icon logout | Pill with avatar initial + user name (from `#httpServletRequest.userPrincipal.name`) + dropdown menu (Profile · Settings · Sign out) |
| **Add Property / Add Transaction** | Centered modal | Right-side slide-in **drawer** with slide animation + blurred backdrop |
| **Reports charts** | Custom CSS donut + bars (inconsistent w/ dashboard) | Chart.js donut + rounded bars (consistent with dashboard) |
| **Hero banner (Dashboard)** | CSS-only text "DREAM HOME FOR SALE" on flat gold | Real property image + carousel arrows/dots + gradient overlay |
| **Property row cards** | Emoji chips (🛏 🛁 👥) | Icon + label chips with proper styling; pin icon for location; heart icon for favorite |
| **Mini cards (Properties)** | Unicode icons | Soft colored icon tiles (blue/green/purple/orange) with Lucide icons |
| **Stat cards (Dashboard & Reports)** | Text symbols | Colored icon tiles (wallet / receipt / money-bag / star / bed) |
| **Pagination** | Plain `‹ 1 ›` | Pill buttons with chevron icons |
| **Footer** | 2 links (“Privacy & Terms (MVP)” + Contact) | 3 links (Privacy Policy · Terms of Service · Contact Support) on every page |
| **Dark mode** | — | Toggle στο topbar dropdown, persistence μέσω `localStorage`, FOUC-free με `fragments/theme-boot.html`, 100+ CSS overrides μέσω `[data-theme="dark"]`, Chart.js axes ενημερώνονται αυτόματα βάσει theme |
| **Design tokens** | Hardcoded values | CSS variables: `--gh-primary`, `--gh-radius-card`, `--gh-shadow-card`, etc. |

**Zero Java / controller / repository changes** — only templates + CSS + one new fragment.

---

## 📁 Files touched

```
src/main/resources/
├── templates/
│   ├── fragments/
│   │   ├── icons.html        (NEW — SVG icon sprite)
│   │   ├── sidebar.html      (rewritten with Lucide icons + logo SVG)
│   │   └── topbar.html       (rewritten with avatar/dropdown)
│   ├── dashboard.html        (hero carousel + icon stat cards)
│   ├── properties.html       (toolbar search, icon chips, drawer)
│   ├── reports.html          (Chart.js charts, drawer, tx toggle)
│   ├── notifications.html    (icon sprite include + Lucide icons)
│   ├── profile.html          (icon sprite include + envelope icon)
│   ├── settings.html         (icon sprite include + Lucide icons)
│   ├── help-center.html      (icon sprite include + Lucide icons)
│   └── login.html            (gradient SVG brand logo)
└── static/
    └── dashboard.css         (+ ~300 lines appended — design tokens, drawer, new components)
```

No existing CSS was deleted — only new rules appended, so the cascade order preserves any legacy layout fallback.

---

## 🚀 Run locally

### Requirements
- **Java 21+**
- **Maven 3.9+**

### Dev profile (H2 in-memory, fastest)
```bash
mvn spring-boot:run
```

Then open **http://localhost:8080**.

Default dev credentials (auto-seeded in dev profile):
- Username: `admin@greenhelios.local`
- Password: `dev-admin-change-me`

H2 console: http://localhost:8080/h2-console (JDBC URL: `jdbc:h2:mem:testdb`, user `sa`, blank password)

### Production profile (PostgreSQL)
```bash
export SPRING_PROFILES_ACTIVE=prod
export DB_URL='jdbc:postgresql://<host>:5432/<database>'
export DB_USERNAME='<db_user>'
export DB_PASSWORD='<db_password>'
export APP_ADMIN_USERNAME='<initial_admin_email>'
export APP_ADMIN_PASSWORD='<initial_admin_password>'

mvn spring-boot:run
```

### Build jar
```bash
mvn clean package -DskipTests
java -jar target/test02-0.0.1-SNAPSHOT.jar
```

### Deploy on Railway (Dockerfile)

Use the repo **Dockerfile**. Set **service variables** (names must match exactly — Spring resolves `${DB_URL}` etc. from the environment):

| Variable | Example / notes |
|---------|-------------------|
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `PORT` | Injected by Railway (optional override) |
| `DB_URL` | Full JDBC URL, e.g. `jdbc:postgresql://HOST:PORT/railway?sslmode=require` |
| `DB_USERNAME` | Database user |
| `DB_PASSWORD` | Database password |
| `APP_ADMIN_USERNAME` | Admin email — also fills **Sign in as demo user** on `/login` |
| `APP_ADMIN_PASSWORD` | Strong password — on startup (**prod** & **dev**) the app inserts/updates this user in Postgres (needed for Railway demo shortcut) |

Profile pictures are stored in **PostgreSQL** (`user_profile_photos`). No persistent filesystem volume is required on Railway.

Health check path: **`/actuator/health`** (see `railway.toml`).  
If the PostgreSQL driver reports `jdbcUrl, ${DB_URL}`, the **`DB_URL` variable is missing** or **`spring.datasource.url` was set in the dashboard to the literal text `${DB_URL}`** instead of setting **`DB_URL`** to the actual JDBC URL.

### Run tests
```bash
mvn test
```

---

## 🔍 Quick smoke-test checklist

After the server starts, verify:

1. **Login** — logo should be a gradient swirl (not an empty circle); **Sign in as demo user** works when Railway `APP_ADMIN_*` vars are set (bootstrap runs on startup)
2. **Dashboard** — hero shows a property photo w/ carousel arrows/dots; 3 stat cards have colored icon tiles
3. **Sidebar** — all 7 items show Lucide SVG icons; active item has blue pill background
4. **Topbar** — shows avatar initial + user name; clicking opens a dropdown with Sign out
5. **Properties → Add Property** — button slides in a drawer from the right (not a centered modal)
6. **Reports → Add Transaction** — drawer opens with Income/Expense toggle pills
7. **Reports charts** — donut + rounded-bar chart render via Chart.js (look matches Dashboard)
8. **Footer** — 3 links on every page: Privacy Policy · Terms of Service · Contact Support

---

## 🧯 Troubleshooting

**Icons show as empty squares**
→ Check that `fragments/icons.html` is included right after `<body>` on the page. All 8 inner templates already have `<div th:replace="~{fragments/icons :: icon-sprite}"></div>`.

**Topbar shows "Signed In User" instead of the username**
→ Means `#httpServletRequest.userPrincipal` is null. You’re likely not logged in. Sign in via `/login`.

**Add Property drawer opens centered instead of right-side**
→ Make sure `dashboard.css` was reloaded (clear the browser cache). The polish rules are at the **bottom** of the file and override the old `.property-modal` ones.

**Chart.js charts don’t render on Reports**
→ Check the browser console: the `chart.js` CDN is loaded in `reports.html`. If offline, you’ll need to vendor it locally.

**Railway: “Sign in as demo user” fails**
→ Set **`APP_ADMIN_USERNAME`** + **`APP_ADMIN_PASSWORD`** alongside **`DB_URL`** / **`DB_USERNAME`** / **`DB_PASSWORD`** on the same web service with **`SPRING_PROFILES_ACTIVE=prod`**. Redeploy/restart once; startup creates the admin in the database. If either admin var is missing, logs show `Skipping admin/demo bootstrap`.

**Railway: PostgreSQL driver / “does not accept jdbcUrl”**
→ Confirm `SPRING_PROFILES_ACTIVE=prod` and that **`DB_URL`**, **`DB_USERNAME`**, and **`DB_PASSWORD`** are defined on the **same service** as the web process. The value of `DB_URL` must start with `jdbc:postgresql://` (not `postgres://`, and not the placeholder string `${DB_URL}`).

---

## 🗂️ Original MVP scope (unchanged)

All original MVP flows keep working exactly as before:
- Spring Security form login
- Properties CRUD (user-scoped)
- Income/expense transactions
- Profile / Settings / Notifications
- Help Center search

---

*Polished on Jan 2026 — icons, drawer, charts & design tokens only. No behavior changes.*
