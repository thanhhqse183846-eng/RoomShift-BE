# Request workflow — Project rows 7–12 (US-05–US-10)

Source: `thanhhqse183846-eng/RoomShift` issues #24–#29. These are the six rows in the supplied screenshot, independently of their source story numbering.

The user confirmed a **12-hour minimum lead time** and requested implementation of US-07 withdrawal as part of this scope. This implementation decision supersedes the earlier draft prohibition for the selected work; it is not a claim of institutional sign-off.

## Rules

- Create only for the authenticated lecturer's session, at least 12 hours before its start. The exact deadline is inclusive. Server time is authoritative; `REQUEST_MINIMUM_LEAD_HOURS` defaults to 12. Session responses include `requestDeadline` for the UI.
- An exclusive session row lock serializes the duplicate-open-request check and insert. Open states are `PENDING` and `NEEDS_REVISION`.
- Withdrawal is available to the owner in either open state and produces `CANCELLED`, history and an inbox notification to the assigned coordinator. It leaves the timetable unchanged and releases the open-request restriction.
- Resubmission is available only in `NEEDS_REVISION` before the session starts. It records the new information, returns to `PENDING` and notifies the assigned coordinator, or all coordinators if unclaimed. `NEED_INFO` in the source denotes the existing `NEEDS_REVISION` API value.
- Claim and release are manual. An open request has one claim owner. Another coordinator receives HTTP 409 when attempting to claim, release, approve or request revision. Repeating one's own claim is idempotent. A request row lock serializes these transitions with withdrawal and approval; approval still takes the target room lock.
- Coordinator lists filter by campus, status and the campus date in UTC+7. Upcoming sessions come first, ordered by start time then request ID. History includes actor, time, action, reason and previous/next state; a per-request sequence keeps equal timestamps in transition order.
- Inbox notifications are persisted in the transaction. SSE is sent after commit. Disconnected subscribers do not turn an already committed operation into a failed response. Inbox reads and read receipts are scoped to the authenticated user.

## API additions

| Method/path under `/api/v1` | Role | Behavior |
|---|---|---|
| GET `/lecturer/requests?status=…` | Lecturer | Filter own requests |
| POST `/lecturer/requests/{id}/withdraw` | Lecturer | Withdraw an owned, open request |
| GET `/coordinator/campuses` | Coordinator | Populate campus filter |
| POST `/coordinator/requests/{id}/claim` | Coordinator | Claim an open request |
| POST `/coordinator/requests/{id}/release` | Claim owner | Release for another coordinator |
| GET `/notifications` | Authenticated | Own inbox, including `requestId` and `sessionId` |
| POST `/notifications/{id}/read` | Notification owner | Mark own notification read |

Request views add `claimedBy`, `claimedByName`, `claimedAt`. Existing endpoints and room-change notification fields remain compatible. Invalid fractional/zero/negative student counts return HTTP 400.

## Migration and verification

Flyway Java migration `V3__request_workflow` preserves V1/V2 checksums and existing data. It updates the original status check, adds claim/history fields and permits request-targeted notifications alongside room-change notifications. Constraint discovery handles PostgreSQL and H2's different names for unnamed checks.

`RequestWorkflowTest` covers the exact deadline, concurrent creation/claim, withdrawal versus approval, authorization, resubmission notifications/history, filters and inbox ownership. CI runs this suite against PostgreSQL 16 as well as the local H2 suite. `NotificationBrokerTest` covers a completed SSE subscriber. Development/test seed sessions use future dates relative to the injected clock, keeping the time-bounded workflow usable on fresh databases.

The paired frontend includes unit tests and six Chromium UI/network-contract tests. Browser tests mock API responses; server transaction and permission checks are verified independently by the backend HTTP tests.
