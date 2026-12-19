# API conventions

The conventions are in [architecture/api-conventions.md](../architecture/api-conventions.md); layering and backend rules are in [`Lylac-one-api/CLAUDE.md`](../../Lylac-one-api/CLAUDE.md). This page does not copy them. It adds only what new endpoints in this work followed.

- Controller → facade → core service → repository. New classes use constructor injection where Spring allows it.
- DTOs live in `sm-shop-model` (`Readable*`); entities are not returned.
- A query parameter with fixed values is checked against an allow-list; a bad value is 400, not ignored.
- A store-owned read takes the store from the authorized context, never from the request body. On `/private/store/{code}/...` call `authorizedGroup` **and** the store-ownership check.
- Errors are thrown (`RestApiException` 400, `ForbiddenException` 403, `ResourceNotFoundException` 404, `ConflictException` 409). Do not use `response.sendError` in new code.
- A new public non-GET route must be added to the list in `EndpointAuthorizationInventoryIntegrationTest`, which is the review point for it.
- Status codes of older endpoints are not uniform: role and store refusals are often 401 rather than 403, and several controllers answer 500 or 503 for client errors (audit BE-8). Changing them is a contract change for the frontends.

After adding or changing a route, run `python docs/api-development/generate_inventory.py` from the repository root.
