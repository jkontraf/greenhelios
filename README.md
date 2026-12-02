# GreenHelios — Real Estate Web App

> **Team project · University of Derby (Mediterranean College)**
> I was the **backend developer**: Spring Boot services and REST controllers, Spring Security authentication, the JPA / PostgreSQL data layer and Flyway database migrations.
> Development commits were pushed from a teammate's account the original repository is [iozark/greenhelios](https://github.com/iozark/greenhelios).

A real estate management web application built with **Spring Boot 3.3 + Java 21 + Thymeleaf + Bootstrap 5**, featuring a fully polished UI layer with dark mode, Chart.js visualizations, SVG icons, and a modern component system.

> **Live demo:** [medteamproject.eu/login](https://www.medteamproject.eu/login) currently offline. See *Getting Started* below to run it locally.


---

## Features

- **Spring Security** form-based authentication
- **Properties CRUD** (user-scoped)
- **Income/expense transactions** with reports
- **Profile / Settings / Notifications / Help Center**
- **Dark mode** with localStorage persistence and FOUC-free initialization
- **Chart.js** donut + rounded-bar charts (consistent across Dashboard & Reports)
- **Slide-in drawers** for Add Property / Add Transaction (right-side, animated)
- **Lucide-style SVG icon sprite** (~35 icons, no external icon font dependency)
- **Responsive design** with CSS design tokens (`--gh-primary`, `--gh-radius-card`, etc.)

---

## Getting Started

### Requirements

- Java 21+
- Maven 3.9+

### Dev profile (H2 in-memory — fastest)

```bash
mvn spring-boot:run
```

Open [http://localhost:8080](http://localhost:8080)

**Default dev credentials** (auto-seeded):

| Field    | Value                      |
|----------|----------------------------|
| Username | `admin@greenhelios.local`  |
| Password | `dev-admin-change-me`      |

**H2 Console:** [http://localhost:8080/h2-console](http://localhost:8080/h2-console)
- JDBC URL: `jdbc:h2:mem:testdb`
- User: `sa` / Password: *(blank)*

---

## Production (PostgreSQL)

```bash
export SPRING_PROFILES_ACTIVE=prod
export DB_URL='jdbc:postgresql://<host>:5432/<database>'
export DB_USERNAME='<db_user>'
export DB_PASSWORD='<db_password>'
export APP_ADMIN_USERNAME='<admin_email>'
export APP_ADMIN_PASSWORD='<admin_password>'

mvn spring-boot:run
```

### Build JAR

```bash
mvn clean package -DskipTests
java -jar target/test02-0.0.1-SNAPSHOT.jar
```

---

## Deploy on Railway

Use the included `Dockerfile`. Set the following environment variables on your Railway service:

| Variable                  | Notes                                                                 |
|---------------------------|-----------------------------------------------------------------------|
| `SPRING_PROFILES_ACTIVE`  | `prod`                                                                |
| `PORT`                    | Injected by Railway automatically                                     |
| `DB_URL`                  | Full JDBC URL, e.g. `jdbc:postgresql://HOST:PORT/railway?sslmode=require` |
| `DB_USERNAME`             | Database user                                                         |
| `DB_PASSWORD`             | Database password                                                     |
| `APP_ADMIN_USERNAME`      | Admin email — also used as "Sign in as demo user" on `/login`        |
| `APP_ADMIN_PASSWORD`      | Strong password — inserted/updated in DB on startup                  |

>  `DB_URL` must start with `jdbc:postgresql://` — not `postgres://`.

**Health check path:** `/actuator/health`

Profile pictures are stored in PostgreSQL (`user_profile_photos`) — no persistent filesystem volume required.

---

## Run Tests

```bash
mvn test
```

---

## Smoke Test Checklist

After startup, verify:

- [ ] **Login** — gradient swirl logo visible; "Sign in as demo user" works
- [ ] **Dashboard** — hero shows property photo with carousel; 3 stat cards with colored icon tiles
- [ ] **Sidebar** — all 7 items show SVG icons; active item has blue pill background
- [ ] **Topbar** — avatar initial + username visible; dropdown with Sign out works
- [ ] **Properties → Add Property** — slides in a drawer from the right
- [ ] **Reports → Add Transaction** — drawer opens with Income/Expense toggle pills
- [ ] **Reports charts** — donut + rounded-bar charts render via Chart.js
- [ ] **Footer** — 3 links on every page: Privacy Policy · Terms of Service · Contact Support

---

## Project Structure (UI layer)

```
src/main/resources/
├── templates/
│   ├── fragments/
│   │   ├── icons.html          ← SVG icon sprite (~35 Lucide-style icons)
│   │   ├── sidebar.html        ← Logo + navigation with icons
│   │   ├── topbar.html         ← Avatar, username, dark mode toggle, dropdown
│   │   └── theme-boot.html     ← FOUC-free dark mode initialization
│   ├── dashboard.html          ← Hero carousel + stat cards
│   ├── properties.html         ← Icon chips, search toolbar, add-property drawer
│   ├── reports.html            ← Chart.js charts + transaction drawer
│   ├── notifications.html
│   ├── profile.html
│   ├── settings.html
│   ├── help-center.html
│   └── login.html              ← Gradient SVG brand logo
└── static/
    └── dashboard.css           ← Design tokens + all component styles
```

> No Java / controller / repository files were modified — UI changes only.

---

## Troubleshooting

| Issue | Fix |
|-------|-----|
| Icons show as empty squares | Ensure `fragments/icons.html` is included right after `<body>` on the page |
| Topbar shows "Signed In User" | You're not logged in — `userPrincipal` is null. Sign in via `/login` |
| Add Property opens as centered modal | Clear browser cache so the updated `dashboard.css` is loaded |
| Chart.js charts don't render | Check browser console; CDN is loaded in `reports.html` — vendor locally if offline |
| Railway: "Sign in as demo user" fails | Set `APP_ADMIN_USERNAME` + `APP_ADMIN_PASSWORD` and redeploy once |
| Railway: PostgreSQL driver error | Confirm `SPRING_PROFILES_ACTIVE=prod` and `DB_URL` starts with `jdbc:postgresql://` |

---

## Tech Stack

- **Backend:** Spring Boot 3.3, Java 21, Spring Security, Spring Data JPA
- **Frontend:** Thymeleaf, Bootstrap 5, Chart.js, Lucide-style SVG icons
- **Database:** H2 (dev) / PostgreSQL (prod)
- **Build:** Maven
- **Deploy:** Railway (Docker)

---

*UI polish pass completed January 2026 — icons, drawers, charts & design tokens. No behavior changes.*
