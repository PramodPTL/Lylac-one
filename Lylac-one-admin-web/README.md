# Lylac-One admin (Angular web app)

Store and platform administration for Lylac-One: pharmacy owners manage their store, and platform
admins manage the platform. Instructions for working on it: [CLAUDE.md](CLAUDE.md); architecture:
[docs/architecture/admin-architecture.md](../docs/architecture/admin-architecture.md).

## Requirements

Node 24 (npm 11). Angular 21.2; the Angular CLI comes from the project (`npx ng ...`), no global install needed.

## Set the backend API

`src/environments/environment.ts` (`apiUrl`, default `http://localhost:8080/api`). A production
build reads `APP_BASE_URL` at run time from `src/assets/env.js` (template: `env.template.js`).

## Run locally

npm ci

npx ng serve -o

http://localhost:4200

## Build app
npm run build

## Sign in

A new database gets one super admin, `admin@shopizer.com` (the Shopizer default, kept for now:
item A4 in [docs/rebranding/rebranding-plan.md](../docs/rebranding/rebranding-plan.md)). In the `dev`
profile its first password is `password`; outside `dev` it comes from `LYLAC_ADMIN_INITIAL_PASSWORD`.
Change it after the first sign-in.

## Built on

This app started from [shopizer-admin](https://github.com/shopizer-ecommerce/shopizer-admin), which is
built on [ngx-admin](https://github.com/akveo/ngx-admin) by Akveo (MIT, see [LICENSE](LICENSE)).
