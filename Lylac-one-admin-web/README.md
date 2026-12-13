# Shopizer Administration (shopizer-admin) Angular web app

## Requirements

Node 24 (npm 11). Angular 21.2; the Angular CLI comes from the project (`npx ng ...`), no global install needed.

# Set backend api



## Run locally

npm ci

npx ng serve -o

http://localhost:4200

## Build app
npm run build

## Run docker images

Assumes your backend runs on http://localhost:8080/api

```
docker run \
-e "APP_BASE_URL=http://localhost:9090/api" \
-it --rm -p 4200:80 shopizerecomm/shopizer-admin
```

Username: admin@shopizer.com

Password: password
