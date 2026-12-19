# Codex independent review

Review date: 2026-12-18  
Scope: active Phases 0 and 1, as recorded in [PHASE_STATUS.md](PHASE_STATUS.md). Read-only source review at the current worktree state; no runtime exploit testing was performed.

## Phase 0: baseline and endpoint audit

### Critical issues

- **Not independently assessed:** baseline test/build processes are marked as running in `PHASE_STATUS.md`. I did not start duplicate Maven or Angular processes. The recorded storefront results were not reproduced in this review.

### Major issues

- **Admin and storefront contract reviews remain outstanding.** `PHASE_STATUS.md` correctly places these in Phases 3 and 4; Phase 0 should not be marked complete until its remaining baseline processes finish and their outcomes are recorded.

### Minor issues

- The issue log says `/api/v1/sec/private/*` is public (SEC-08), but a source search found no `/api/v1/sec` controller mapping in `sm-shop/src/main/java`. With no mapped handler, a request normally ends in 404 even if no security chain matches. Remove or reframe SEC-08 unless the endpoint inventory finds a real mapping (including generated or dynamically registered handlers); unmatched URL patterns alone do not establish an exposed endpoint.

### Security concerns

- No new Phase 0 security conclusion beyond the confirmed Phase 1 items below. The broad statement “no chain matches, so endpoint is unauthenticated” in `authentication-authorization.md` needs the qualification that an actual handler must also be mapped.

### Missing tests

- Record the exact command, completion state, and results for each baseline suite. For endpoint security, inventory mapped handlers and effective chain selection; do not infer exposure only from paths that have no handler.

### Architectural concerns

- None beyond the current reliance on imperative authorization, which is documented as existing architecture. Resolve role policy via an owner decision rather than silently inventing a role-to-endpoint matrix.

### Recommended fixes

- Finish and record the in-flight baseline commands, then use their results as the comparison point for Phases 1 and 2.
- Validate SEC-08 against actual registered handlers before tracking it as a vulnerability.

## Phase 1: authentication, authorization, and isolation

### Critical issues

- **SEC-01 confirmed by source.** `UserApi.update` calls `authorizedGroups(authenticatedUser, user)` and then `userFacade.update(...)` without first requiring a role or checking that the target user belongs to the request store ([UserApi.java:138](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v1/user/UserApi.java:138), [UserFacadeImpl.java:397](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/facade/user/UserFacadeImpl.java:397)). The facade loads the target globally by id and passes the request DTO through `converPersistabletUserToUser`, allowing the request to influence persisted user fields; there is no target-store-scoped lookup in this method. `authorizedGroups` only blocks a non-superadmin from submitting the `SUPERADMIN` group; it does not authorize the caller or protect other group assignments. Add role authorization and a store-scoped target lookup before mutation, with explicit self/admin/superadmin rules. Do not allow generic profile update to change credentials or ownership; handle password changes in a separately authorized flow. Add cross-store and self/other-user regression tests.

- **SEC-02 confirmed in part.** `UserApi.create` does require an allowed caller group and request-store authorization for non-superadmins ([UserApi.java:110](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v1/user/UserApi.java:110)). However, `authorizedGroups` only rejects an attempted `SUPERADMIN` assignment; the created user is populated from the submitted DTO ([UserFacadeImpl.java:305](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/facade/user/UserFacadeImpl.java:305)). Confirm that submitted store/group data cannot assign another tenant or grant other privileged groups. Prefer deriving store from the resolved `MerchantStore` and explicitly allowlisting assignable groups by caller role. Cover non-superadmin attempts to assign every privileged group and another store.

- **SEC-03 confirmed.** `CustomerPopulator.populate` copies a positive body `id` into the entity ([CustomerPopulator.java:57](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/populator/customer/CustomerPopulator.java:57)). Public registration calls the overload that creates/populates a customer and then persists with `saveOrUpdate` ([CustomerFacadeImpl.java:344](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/controller/customer/facade/CustomerFacadeImpl.java:344)). A client-controlled id can therefore turn a nominal registration into an update/merge of an existing customer if the persistence layer accepts the id. Ensure create/registration always constructs an entity with a null id; preserve ids only on separately authorized update paths. Add an integration test attempting registration with an existing account id and assert no field, password, group, or store link changes.

### Major issues

- **SEC-04 likely shares SEC-03’s root cause.** The admin customer-create implementation also calls the populator with a new entity at [CustomerFacadeImpl.java:633](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/controller/customer/facade/CustomerFacadeImpl.java:633). Verify the exact `/private/customer` call path and add the same forged-id regression case, including cross-store target ids.

- **SEC-05 reset-link poisoning requires source confirmation before the fix is accepted.** `ResetPasswordRequest` exposes caller-controlled `returnUrl`, but the code path constructing the reset email was not fully traced in this pass. Bind redirect destinations to trusted store configuration or allowlisted relative paths, and test absolute URLs, protocol-relative URLs, traversal, and reused reset tokens. Do not treat the existing log text alone as verification that the one-use token behavior is correct.

- **SEC-06 remains a broad, unverified family.** The listed mapper files accept identifiers, but this pass did not trace all create/update facade and service call paths. Each write must load an existing id scoped to the request store before applying request fields; for creates, ignore client ids. Require one cross-store test per resource family rather than a mapper-only unit test.

- **SEC-07 needs focused confirmation.** The store API includes a PUT update and its own role branches ([MerchantStoreApi.java](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v1/store/MerchantStoreApi.java:263)); inspect `PersistableMerchantStorePopulator` and the full delete handler to confirm whether store ownership/parent fields can be changed by a store admin. A parent relationship that broadens catalog lookup must be superadmin-only and validated against cycles/invalid parentage.

### Minor issues

- Existing status notes name the most dangerous paths but do not yet include tests reproducing them. Treat every “Open (read)” item as a hypothesis confirmed only at source level, not as a demonstrated exploit.

### Security concerns

- `UserApi.password` only requires the private API chain and then delegates by target id; `UserFacadeImpl.changePassword` checks the target user’s current password but does not check caller role, target store, or that the target id is the authenticated user ([UserApi.java:154](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v1/user/UserApi.java:154), [UserFacadeImpl.java:481](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/facade/user/UserFacadeImpl.java:481)). This is a missing authorization boundary even if the caller must know the target’s current password. Require self-targeting or a properly authorized administrative reset, with store checks and tests.
- The `UserApi.update` path is the highest-priority cross-store and privilege audit item because the target is loaded globally by id before update.
- SEC-08 should not be called a public API vulnerability without a mapped endpoint.

### Missing tests

- No Phase 1 regression tests were found in the current tree for SEC-01 through SEC-08; `ISSUES_LOG.md` also lists no tests for them. Required minimum: non-admin caller, store A admin targeting store B id, allowed same-store update, protected superadmin, forged customer id in public/private create, privilege-group injection, reset poisoning/replay, and `/api/v1/sec` mapping verification.
- Verify tests assert persisted state and access status, not merely that the facade method was called.

### Architectural concerns

- Role-to-endpoint policy is explicitly unresolved (SEC-09). Avoid scattering guessed role rules during this phase. The owner should define the policy; meanwhile, the implementation must still deny access unless a concrete existing authorization rule grants it.
- Separate create, profile update, password change, and administrative reset contracts. Reusing broad persistence populators for untrusted create/update payloads makes mass assignment and ID takeover easier.

### Recommended fixes

- Add reproducing backend integration tests first for SEC-01, SEC-02, SEC-03/04, and password change authorization.
- Apply explicit controller role checks plus facade-level target/store checks so non-controller call sites cannot bypass authorization.
- For DTO mapping, ignore IDs and ownership/group fields unless the authenticated operation explicitly permits them; source tenant ownership from the resolved store.
- Trace SEC-05 through token persistence and email URL construction; prove token invalidation on first successful use.
- Split SEC-06 into resource-specific findings with endpoint, mapper, facade, and regression test references.
- Keep SEC-09 and FUNC-01 as owner decisions; do not quietly alter role semantics.

## Overall review disposition

Phase 1 is **not ready to close**. SEC-01 and SEC-03 are confirmed high-impact source-level risks, the password endpoint has a separate authorization gap, and the Phase 1 regression tests are absent. SEC-08 currently appears to be a false positive unless an actual handler is identified. No implementation files were modified and no tests were run as part of this read-only review.

## Follow-up source trace (2026-12-18)

This follow-up traced SEC-05, SEC-07, and more of SEC-02/06 against the current checkout. The working tree still has no modified application source files, so these observations are about code already present at the reviewed revision. The status table in `ISSUES_LOG.md` should be reconciled with this source before implementation begins.

### SEC-05: partial mitigation present; residual link construction risk

- `ResetUserPasswordApi.passwordResetRequest` now checks the origin parsed from `returnUrl` against `CorsOriginPolicy` before delegating ([ResetUserPasswordApi.java:77](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v1/user/ResetUserPasswordApi.java:77)). This blocks arbitrary unlisted origins if the CORS allowlist is correctly configured.
- The facade still takes the complete caller-supplied URL and concatenates the reset path/token onto it ([UserFacadeImpl.java:843](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/facade/user/UserFacadeImpl.java:843)). Any path on an allowlisted origin is accepted; the check is origin-only, not an exact configured storefront base URL/path. A misconfigured/shared allowlist or a same-origin attacker-controlled redirect/page can therefore still receive or expose the reset URL. Prefer deriving the base URL from trusted per-store configuration and accepting only a documented relative storefront path if configurability is required.
- The successful reset path clears `CredentialsReset` before saving ([UserFacadeImpl.java:900](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/facade/user/UserFacadeImpl.java:900)); token replay is invalidated in this method. SEC-05's “token stays valid after use” claim is stale for this source path. Confirm persistence and concurrency behavior with a second-use integration test.
- Tests needed: reject an unlisted origin; reject or safely normalize a path/URL targeting a non-reset route on an allowed host; accept the legitimate storefront reset URL; assert the token cannot be used a second time.

### SEC-07: current controller has meaningful protections

- Store update checks user permission against the path code, overwrites body code with the path code, limits parent/retailer changes to platform admins, and restricts slug changes to platform admins ([MerchantStoreApi.java:270](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v1/store/MerchantStoreApi.java:270)). Store deletion explicitly requires `SUPERADMIN` after path-store authorization ([MerchantStoreApi.java:422](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v1/store/MerchantStoreApi.java:422)). The issue log's broad claim that any store admin can delete a store or set its parent is not accurate for these handlers.
- `StoreFacadeImpl.mergePersistableMerchantStoreToMerchantStore` loads by the path code and resets the request DTO id to the loaded entity id before population ([StoreFacadeImpl.java:315](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/controller/store/facade/StoreFacadeImpl.java:315)). The delete facade likewise loads by code; the controller enforces SUPERADMIN. SEC-07's recorded exploit is not supported by these handlers. Mark SEC-07 resolved by source review and add integration coverage for non-SUPERADMIN delete and attempted parent change before calling it test-verified.

### SEC-02: cross-store assignment and role assignment remain exposed on user create

- `UserApi.create` limits callers to `SUPERADMIN`, `ADMIN`, or `ADMIN_RETAIL`, and checks the resolved request store for non-superadmins ([UserApi.java:110](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api/v1/user/UserApi.java:110)). However, `PersistableUserPopulator` replaces that store with any code in `PersistableUser.store` ([PersistableUserPopulator.java:62](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/populator/user/PersistableUserPopulator.java:62)). The controller's store authorization therefore does not constrain the created user's owner store.
- The populator resolves and assigns all submitted group names ([PersistableUserPopulator.java:86](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/populator/user/PersistableUserPopulator.java:86)). `authorizedGroups` rejects only `SUPERADMIN`; it does not restrict `ADMIN` or other privileged groups to the caller's authority. A store admin can request another privileged group unless other data constraints prevent it. Derive store ownership from the resolved request context and enforce a caller-specific role allowlist in the facade. Test other-store assignment and each privileged group.

### SEC-06: confirmed ownership gaps in the tax-class family; other listed resources need endpoint-by-endpoint proof

- `TaxFacadeImpl.updateTaxClass` reads the target using `taxClassService.getById(id)` without a store argument, but explicitly compares the loaded entity's `MerchantStore.code` with the request store before mapping/saving ([TaxFacadeImpl.java:136](/C:/Users/itspr/lylac-worktrees/main/Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/facade/tax/TaxFacadeImpl.java:136)). This blocks a cross-store update for an existing row. The unscoped lookup can be improved for query isolation, but it is not the takeover described by SEC-06.
- `TaxFacadeImpl.updateTaxRate` uses a store-scoped lookup (`taxRateService.getById(id, store)`) before mapping/saving (around line 298), so the broad claim that tax-rate updates blindly save client ids is not accurate for this method.
- SEC-06 should be decomposed by endpoint and entity ownership. A mapper's `setId(source.getId())` alone is not proof of takeover; the relevant question is whether the facade loads and validates the path/body id in the resolved tenant before save.
