# TechDesk — Security Review (Phase 6.4)

**Scope:** Structured self-review of the TechDesk backend (OWASP Top 10 focus).
**Method:** For each vulnerability — (1) attack vector, (2) a test that **fails** against the
vulnerable code proving the exploit, (3) the fix, (4) the same test **passing** after the fix.
**Result:** 5 confirmed vulnerabilities found and fixed. All fixes ship with regression tests
(`mvn test` → BUILD SUCCESS across the affected services).

> Multi-tenancy note: cross-tenant isolation is already enforced at the ORM layer (schema-per-tenant
> routing from the JWT `tenantId`). Every finding below is a **within-tenant** broken-access-control or
> mass-assignment flaw — i.e. exploitable by a legitimate low-privilege user against their own tenant.

---

## V1 — IDOR: any employee can read any ticket by ID
**OWASP A01:2021 – Broken Access Control (BOLA / IDOR)** · Severity: **High**

**Where:** `ticket-service` — `TicketController.getTicket` → `TicketService.getTicketDetail`.

**Attack vector.** `GET /api/tickets/{id}` had no `@RequiresPermission` and the service loaded the
ticket by id with **no ownership check** (`ticketRepository.findById(id)`), returning it regardless of
who asked. An authenticated EMPLOYEE could enumerate/guess ticket UUIDs and read other employees'
tickets — including titles, descriptions and public comments — directly contradicting the spec
("an employee cannot see other employees' tickets"). IT_STAFF could likewise read tickets not
assigned to them.

**Failing test (pre-fix).** `TicketServiceTest.getTicketDetail_employeeReadingOthersTicket_throwsNotFound`
and `...staffReadingUnassignedTicket_throwsNotFound` — assert a non-owner gets `TicketNotFoundException`.
Against the old code the ticket was returned, so the assertion failed.

**Fix.** `getTicketDetail` now takes `callerId` and enforces object-level authorization: an EMPLOYEE
must be the `reporterId`; IT_STAFF must be the `assignedTo`; managers/admins are unrestricted.
Non-owners get `TicketNotFoundException` (404, not 403 — don't confirm existence). Controller passes
the authenticated user id.

**Passing test (post-fix).** All three tests pass, incl. `getTicketDetail_manager_allowed`
(privileged read still works) and the existing internal-comment-filtering test (now called as the owner).

---

## V2 — IDOR: read another employee's gadget request
**OWASP A01:2021 – Broken Access Control (BOLA / IDOR)** · Severity: **Medium**

**Where:** `gadget-service` — `GadgetRequestService.get` (via `load(id)`).

**Attack vector.** `GET /api/gadget-requests/{id}` requires only `GADGET_REQUEST_READ`, which every
EMPLOYEE holds, and the service did a bare `findById` with no owner check. The `list` endpoint already
scoped employees to their own rows (`findByEmployeeId`), proving the intended rule — but `get` omitted
it, so any employee could read another employee's request (gadget type, reason, approval decision,
reserved asset) by id.

**Failing test (pre-fix).** `GadgetRequestServiceTest.get_employeeReadingOthersRequest_throwsNotFound`
— asserts a non-owner employee gets `GadgetRequestNotFoundException`. Old code returned the request.

**Fix.** Added `loadOwned(id)`: if the caller is an employee and is not the request's `employeeId`,
throw `GadgetRequestNotFoundException`. `get` now uses it. Privileged roles unrestricted.

**Passing test (post-fix).** Passes, plus `get_employeeReadingOwnRequest_ok` and
`get_managerReadingAnyRequest_ok` confirm legitimate access is preserved.

---

## V3 — IDOR (state-changing): cancel another employee's gadget request
**OWASP A01:2021 – Broken Access Control (BOLA / IDOR)** · Severity: **High**

**Where:** `gadget-service` — `GadgetRequestController.cancel` → `GadgetRequestService.cancel`.

**Attack vector.** `PATCH /api/gadget-requests/{id}/cancel` is guarded by only `GADGET_REQUEST_READ`
(the read permission every employee has), and `cancel` loaded via the unchecked `load(id)`. An
employee could cancel **any** other employee's non-terminal gadget request in the tenant — a
denial-of-service / tampering primitive against colleagues' procurement.

**Failing test (pre-fix).** `GadgetRequestServiceTest.cancel_employeeCancellingOthersRequest_throwsNotFound`
— asserts non-owner cancel throws and `save` is never called. Old code cancelled and saved.

**Fix.** `cancel` now loads via `loadOwned(id)` (same ownership guard as V2), so an employee can only
cancel their own request; managers/staff unrestricted.

**Passing test (post-fix).** Passes (`verify(requestRepository, never()).save(any())`).

---

## V4 — Broken access control: employee reads the entire tenant asset inventory
**OWASP A01:2021 – Broken Access Control** · Severity: **Medium**

**Where:** `asset-service` — `AssetPermissionEvaluator` + `AssetController` list/get/history.

**Attack vector.** The evaluator granted `ASSET_READ` to `EMPLOYEE`, and the tenant-wide endpoints
`GET /api/assets`, `GET /api/assets/{id}`, and `GET /api/assets/{id}/history` require only `ASSET_READ`.
So any employee could list every asset in the tenant and pull each asset's full **assignment history**
— i.e. who else holds/held every device (colleague PII). The code comment claimed "employees may read
only their own assigned assets," but nothing enforced it; only `/api/assets/mine` was actually scoped.

**Failing test (pre-fix).** `AssetPermissionEvaluatorTest.employeeHasNoTenantWideRead` — asserts an
EMPLOYEE does **not** hold `ASSET_READ`. Old map granted it, so it failed.

**Fix.** Split the permission: introduced `ASSET_READ_OWN` (backs `/mine`) and restricted EMPLOYEE to
`ASSET_READ_OWN` only — no tenant-wide `ASSET_READ`. Staff/manager/admin keep `ASSET_READ`; AUDITOR
(compliance oversight) keeps tenant-wide read by design. `GET /api/assets/mine` now requires
`ASSET_READ_OWN`.

**Passing test (post-fix).** `employeeHasNoTenantWideRead` and `staffHasTenantWideRead` both pass.

---

## V5 — Privilege escalation via mass assignment (role / status)
**OWASP A01 (Broken Access Control) + A08 (Software & Data Integrity — mass assignment)** · Severity: **High**

**Where:** `user-service` — `UserService.updateUser` / `createUser` / `inviteUser`.

**Attack vector.** `UpdateUserRequest` (and create/invite) carry `roleId` and `status`, persisted with
**no validation**: the role was checked only to *exist*, never against a permitted tier, and status was
any free string. A tenant `COMPANY_ADMIN` (holder of `USER_UPDATE`) could set any user's `roleId` — including
the platform `SUPER_ADMIN` role — promoting anyone (including themselves) to platform administrator, and
could set arbitrary/undefined `status` strings that bypass the account-state model.

**Failing test (pre-fix).** `UserServiceTest.updateUser_toSuperAdmin_throwsForbidden`,
`createUser_superAdminRole_throwsForbidden`, and `updateUser_invalidStatus_throws`. Old code saved the
SUPER_ADMIN role / accepted `"GOD_MODE"`, so the "throws" assertions failed.

**Fix.** `assertAssignableRole()` rejects platform-only roles (`SUPER_ADMIN`) on create/invite/update
with `ForbiddenRoleAssignmentException` (403); `assertValidStatus()` restricts status to
{`ACTIVE`,`INACTIVE`,`SUSPENDED`} with `InvalidUserStatusException` (400). SUPER_ADMIN is a
public-schema identity and must never be assignable to a tenant user.

**Passing test (post-fix).** All three pass; existing create/invite/update tests still green.

---

## Summary

| # | Vulnerability | OWASP | Service | Fix | Regression test |
|---|---|---|---|---|---|
| V1 | Ticket read IDOR | A01 | ticket | Owner/assignee check in `getTicketDetail` | `TicketServiceTest` (3) |
| V2 | Gadget read IDOR | A01 | gadget | `loadOwned` in `get` | `GadgetRequestServiceTest` |
| V3 | Gadget cancel IDOR | A01 | gadget | `loadOwned` in `cancel` | `GadgetRequestServiceTest` |
| V4 | Asset inventory over-read | A01 | asset | `ASSET_READ_OWN` split | `AssetPermissionEvaluatorTest` |
| V5 | Role/status privilege escalation | A01+A08 | user | Role/status whitelist | `UserServiceTest` (3) |

### Also verified SAFE during the review (no change needed)
- **Ticket create mass assignment** — `CreateTicketRequest` exposes no `status`/`priority`/`assignedTo`;
  priority comes from the engine, reporter from the security context.
- **Notification IDOR** — `markRead` uses `findByIdAndUserId`; all reads are user-scoped.
- **User response leakage** — `UserResponse` never includes `passwordHash`/tokens.
- **JWT validation** — parser pins HMAC via `verifyWith` + `parseSignedClaims` (rejects `alg=none` and
  algorithm confusion), enforces `exp`, and rejects refresh-type tokens on access endpoints.
- **Asset double-assign / cross-tenant mutation** — guarded by `isAssigned()` + tenant schema routing.

### Latent trap noted (not a live vuln)
The tenant seed's asset permission codes (`ASSET_VIEW`/`ASSET_CREATE`/`ASSET_ASSIGN`) don't match the
codes asset-service actually checks (`ASSET_READ`/`ASSET_READ_OWN`/…). asset-service uses its own
hardcoded `AssetPermissionEvaluator`, so the DB seed is inert for assets — but anyone assuming the seed
governs asset authz would be misled. Recommend reconciling the seed in a later cleanup.
