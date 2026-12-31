# Lylac-One Based on Shopizer  (Java 25: build and runtime)

Lylac-One stack (from `pom.xml`; the build files win over this text): Shopizer 3.2.5 modules on
Java 25 (Temurin 25 LTS), Spring Boot 4.2 (Spring Framework 7, Spring Security 7), Hibernate 7,
Jackson 3, springdoc-openapi 3, Drools 10, Infinispan 16 (CMS file store), Flyway, PostgreSQL 16
at runtime, H2 and JUnit Jupiter 6 in tests. Maven wrapper 3.9 (`mvnw`).

Quick start (PowerShell, from `Lylac-one-api/`, `JAVA_HOME` pointing at a JDK 25):

	.\mvnw.cmd clean install                  # build and run all tests
	.\mvnw.cmd clean install -DskipTests      # build sm-shop\target\shopizer.jar only
	$env:DB_URL="jdbc:postgresql://localhost:5432/shopizer?currentSchema=salesmanager,lylac_storefront"
	$env:DB_USER="shopizer"; $env:DB_PASSWORD="<your local password>"
	cd sm-shop; java -jar target\shopizer.jar --spring.profiles.active=postgres,dev

The app listens on port 8080 (`SERVER_PORT` changes it). Check it with
http://localhost:8080/actuator/health and http://localhost:8080/swagger-ui/index.html (OpenAPI JSON:
`/v3/api-docs`). Run it from `sm-shop/`: the CMS file store (`files/store`, `files/repos`) is
relative to the working directory.


Java open source e-commerce software

Headless commerce and Rest api for ecommerce

- Catalog
- Shopping cart
- Checkout
- Merchant
- Order
- Customer
- User

Shopizer Headless commerce consists of the following components:


Access the headless api: http://localhost:8080/swagger-ui/index.html


See the demo: [**New demo on the way 2025]
-------------------
Headless demo Available soon

1.  Run from Docker images:

From the command line:

```
docker run -p 8080:8080 shopizerecomm/shopizer:latest
```
       
2. Run the administration tool

⋅⋅⋅ Requires the java backend to be running

```
docker run \
 -e "APP_BASE_URL=http://localhost:8080/api" \
 -p 82:80 shopizerecomm/shopizer-admin
```


3. Run react shop sample site

⋅⋅⋅ Requires the java backend to be running

```
docker run \
 -e "APP_MERCHANT=DEFAULT"
 -e "APP_BASE_URL=http://localhost:8080"
 -p 80:80 shopizerecomm/shopizer-shop-reactjs
```

API documentation:
-------------------


Get the source code:
-------------------
Clone the repository:
     
	 $ git clone git://github.com/shopizer-ecommerce/shopizer.git
	 

To build the application:
-------------------

1. Shopizer backend


From the command line:

	$ cd Lylac-one-api
	$ ./mvnw clean install
	$ cd sm-shop
	$ ../mvnw spring-boot:run   (or java -jar target/shopizer.jar, see Quick start above)

2. Shopizer admin

Form compiling and running Shopizer admin consult the repo README file

3. Shop sample site

Form compiling and running Shopizer admin consult the repo README file


### Access the application:
-------------------

Access the headless web application at: http://localhost:8080/swagger-ui/index.html


The instructions above will let you run the application with default settings and configurations.
Lylac-One runs on PostgreSQL (profile `postgres`, settings `DB_URL`, `DB_USER`, `DB_PASSWORD`). Please read the instructions on how to configure an email server and configure other subsystems

Settings every non-`dev` environment must provide (the `dev` profile has safe local defaults):

| Variable | What |
|---|---|
| `LYLAC_JWT_CUSTOMER_SECRET` | Signs customer tokens. At least 64 bytes, random, different from the admin secret. Startup fails outside `dev` if it is missing or weak. |
| `LYLAC_JWT_ADMIN_SECRET` | Signs admin tokens, same rules. Generate each with `openssl rand -base64 64`. |
| `LYLAC_CORS_ALLOWED_ORIGINS` | Comma-separated storefront and admin URLs allowed to call the API from a browser. |
| `LYLAC_ENCRYPTION_KEY` | Encrypts stored payment and shipping settings: 16, 24 or 32 random ASCII characters (`openssl rand -hex 16`). Startup fails outside `dev` without it. Changing it makes saved settings unreadable. |

Never commit these values. Changing a token secret signs everyone of that role out.

Database pool (optional). The pool is read from `db.maxPoolSize` and `db.connectionTimeoutMs` in `sm-shop/src/main/resources/database.properties` (copied from `database.properties.example`, which reads the variables below); a copy made before 2026-12-22 has a fixed `db.maxPoolSize=8`, so update it:

| Variable | Default | What |
|---|---|---|
| `DB_MAX_POOL_SIZE` | 20 | Connections per backend instance. Each request uses one; keep instances × pool size below PostgreSQL's `max_connections` (100 by default). |
| `DB_CONNECTION_TIMEOUT_MS` | 5000 | How long a request waits for a free connection before it fails with 500. |
| `DB_GENERIC_PLANS` | true | PostgreSQL keeps one plan per statement and connection instead of planning a statement ten times first (`plan_cache_mode=force_generic_plan`). The product queries join 36 tables and need this. Read from `application-postgres.yml`, not `database.properties`. A connection pooler such as PgBouncer refuses the setting unless it ignores the startup parameter `options`; then set it to `false` and set `plan_cache_mode` on the database role. |

Monitoring (optional). Only `/actuator/health` is public (audit SEC-05). Prometheus metrics and the `/actuator` index are off, because they show request counts, internal error types and pool figures to anyone:

| Variable | Default | What |
|---|---|---|
| `LYLAC_ACTUATOR_EXPOSURE` | `health` | Actuator endpoints served over HTTP, comma separated, for example `health,prometheus`. |
| `MANAGEMENT_SERVER_PORT` | (the API port) | Serves the actuator on its own port. Set it to a port that only the monitoring network can reach before you add `prometheus`. Health then answers on that port only, so point health checks there. |

Storefront features that wait for outside approval (optional, [ADR 0044](../docs/decisions/0044-storefront-feature-switches.md)). All four are off in code and stay off there: a deploy turns one on by setting its variable to `true` and restarting. [`storefront-features.env.example`](storefront-features.env.example) has all four set to `true`; use only the lines whose advice is in. While a feature is off, its routes answer 404 and both frontends hide it.

| Variable | Default | Turn on only after |
|---|---|---|
| `LYLAC_STOREFRONT_FEATURES_OFFERS` | `false` | Accountant and lawyer have checked the offer rules. |
| `LYLAC_STOREFRONT_FEATURES_REVIEWS` | `false` | A lawyer has checked the review rules. |
| `LYLAC_STOREFRONT_FEATURES_ARTICLES` | `false` | A lawyer has checked, and a named medical reviewer has approved every published article. |
| `LYLAC_STOREFRONT_FEATURES_ANALYTICS` | `false` | A lawyer has checked the analytics counters. |

Ids come from one PostgreSQL sequence per table (migration V23, audit PERF-01), not from the `SM_SEQUENCER` table, which is kept but no longer read. A build from before V23 must not run against a migrated database: it would hand out ids the sequences have already used.

Response compression. JSON answers of 2 KB or more are gzip-compressed for clients that send `Accept-Encoding: gzip` (`server.compression.*` in `application.properties`, audit PERF-02). A product list carries about 1.8 KB of JSON per product, so a page of 100 drops from about 160 KB to a small fraction on the wire. A list page runs the same 11 or so SQL statements whatever its size (measured on H2 on 2026-12-23: store and storefront settings, category, count, page, pharmacy details), so there is no per-product query to remove. If a reverse proxy compresses instead, turn this off with `SERVER_COMPRESSION_ENABLED=false`.


### Documentation:
-------------------

Documentation available [<https://shopizer-ecommerce.github.io/documentation/>](http://localhost:8080/swagger-ui/index.html)

ChatOps <https://shopizer.slack.com>  - Join our Slack channel <https://communityinviter.com/apps/shopizer/shopizer>

More information is available on shopizer web site here <http://www.shopizer.com>

### Participation:
-------------------

If you have interest in giving feedback or for participating to Shopizer project in any way
Feel to use the contact form <http://www.shopizer.com/contact.html> and share your email address
so we can send an invite to our Slack channel

### How to Contribute:
-------------------
Fork the repository to your GitHub account

Clone from fork repository
-------------------

       $ git clone https://github.com/yourusername/shopizer.git

Build application according to steps provided above


Create new branch in your repository
-------------------

	   $ git checkout -b branch-name


Push your changes to Shopizer
-------------------

Please open a PR (pull request) in order to have your changes merged to the upstream


