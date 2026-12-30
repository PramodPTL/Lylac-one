# Lylac-One

Running the project locally on Windows (PowerShell). Project overview: [docs/product/product-brief.md](docs/product/product-brief.md).

| App | Folder | Address |
|---|---|---|
| Backend | `Lylac-one-api/` | http://localhost:8080 |
| Admin | `Lylac-one-admin-web/` | http://localhost:4200 |
| Storefront | `Lylac-One_Frontend/` | http://localhost:3000 |

## Requirements

- JDK 25
- Node 24 or newer, with npm
- PostgreSQL 16

## First-time setup

Run from the repository root.

1. **Database settings.** The backend reads `Lylac-one-api/sm-shop/src/main/resources/database.properties` (gitignored). If it is missing, copy `database.properties.example` from the same folder and fill in your local port, user and password. The file is packaged into the jar, so rebuild after changing it.

2. **Build the backend:**

   ```powershell
   cd Lylac-one-api
   .\mvnw.cmd clean install -DskipTests
   ```

3. **Storefront** (the copy is only needed when `.env.local` does not exist):

   ```powershell
   cd Lylac-One_Frontend
   npm ci
   if (-not (Test-Path .env.local)) { Copy-Item .env.example .env.local }
   ```

4. **Admin:**

   ```powershell
   cd Lylac-one-admin-web
   npm ci
   ```

## Run

Start the database first, then each app in its own terminal, from the repository root.

### 1. Database

This is for a portable PostgreSQL 16 in `%USERPROFILE%\tools` on port 5433. Skip it if your PostgreSQL already runs as a service.

```powershell
& "$env:USERPROFILE\tools\pgsql16\bin\pg_ctl.exe" -D "$env:USERPROFILE\tools\pgdata16" -l "$env:USERPROFILE\tools\pgdata16.log" start
```

### 2. Backend

```powershell
cd Lylac-one-api\sm-shop
java -jar target\lylac-one.jar "--spring.profiles.active=postgres,dev"
```

Run it from `sm-shop`, because the file store path is relative to it. It is ready when http://localhost:8080/actuator/health reports `UP`. API docs: http://localhost:8080/swagger-ui/index.html

The `dev` profile lets Hibernate update the local database schema.

### 3. Storefront

```powershell
cd Lylac-One_Frontend
npm run dev
```

### 4. Admin

```powershell
cd Lylac-one-admin-web
npm start
```

## Stop

Press `Ctrl+C` in each app's terminal. To stop the portable database:

```powershell
& "$env:USERPROFILE\tools\pgsql16\bin\pg_ctl.exe" -D "$env:USERPROFILE\tools\pgdata16" stop
```

More detail: [backend](Lylac-one-api/CLAUDE.md), [admin](Lylac-one-admin-web/CLAUDE.md), [storefront](Lylac-One_Frontend/CLAUDE.md).
