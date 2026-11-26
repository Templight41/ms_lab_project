# Expense Splitter

A simple Splitwise-style app built from three Spring Boot microservices. Each service has its own PostgreSQL database, and an Nginx gateway sits in front. See [plan.md](plan.md) for the full design.

```
                 Client
                   │
                   ▼
            ┌─────────────┐
            │ Nginx :80   │  (API gateway)
            └─────────────┘
         │         │          │
         ▼         ▼          ▼
   User :8081  Group :8082  Expense :8083
       │           │            │
       ▼           ▼            ▼
   users_db    groups_db    expenses_db

  Group   ──► User    (does this user exist?)
  Expense ──► Group   (are these users members?)
  Expense ──► User    (names for balances)
```

## Run

```bash
docker compose up --build -d   # first build takes a few minutes
open http://localhost          # web UI
./demo.sh                      # runs the demo from plan.md §11 against http://localhost
docker compose down -v         # stop and wipe the databases
```

## Web UI

`web/` is a static page (plain HTML/CSS/JS, no build step) served by its own `nginx:alpine` container and routed by the gateway at `/`. It calls the API on the same origin, so CORS isn't needed. It lets you:

- add users, and create and select groups
- add or remove group members
- add expenses with an equal split across the members you tick
- see balances and the simplified "who pays whom" list, and record a payment with one click

Edits to `web/` show up on refresh, since the folder is mounted read-only into the container.

Only the gateway is exposed (port 80). Services call each other directly by container name.

## API (via http://localhost)

| Method | Path | Description |
|---|---|---|
| POST | `/api/users` | Create user `{name, email}` |
| GET | `/api/users/{id}` | Get user |
| GET | `/api/users?ids=1,2,3` | Batch get users |
| GET | `/api/users/{id}/exists` | `true` / `false` |
| POST | `/api/groups` | Create group `{name, createdBy}` (creator becomes a member) |
| GET | `/api/groups` | List all groups |
| GET | `/api/groups/{id}` | Get group with member IDs |
| POST | `/api/groups/{id}/members` | Add member `{userId}` |
| GET | `/api/groups/{id}/members` | List member IDs |
| DELETE | `/api/groups/{id}/members/{userId}` | Remove member |
| POST | `/api/expenses` | Add expense `{groupId, paidBy, amount, description, participants[]}`, split equally |
| GET | `/api/expenses/groups/{groupId}` | List expenses with splits |
| GET | `/api/expenses/groups/{groupId}/balances` | Net balance per user (+ means the user is owed) |
| GET | `/api/expenses/groups/{groupId}/simplify` | Minimal who-pays-whom list |
| POST | `/api/settlements` | Record payment `{groupId, fromUser, toUser, amount}` |

Errors are returned as `{"error": "...", "message": "..."}`, with status 400 (validation, or user not a member), 404 (not found), or 503 (a downstream service is unreachable).

## Notes

- Equal splits round down to the paisa. The leftover goes to the payer's share, or to the first participant if the payer isn't in the split.
- Changes from plan.md: Nginx forwards `Host $host` (Tomcat rejects the upstream names because they contain `_`). Dockerfiles are multi-stage, so no local Maven build is needed. Compose waits for Postgres healthchecks. Lombok is pinned to 1.18.42 so local builds also work on JDK 25.
- Local run without Docker: start Postgres, then `mvn spring-boot:run` in each service folder. The defaults point at `localhost`.
