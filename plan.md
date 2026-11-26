# Expense Splitter — Microservices Project Plan

A simple Splitwise-style app built from three Spring Boot microservices. Each service has its own PostgreSQL database, and Nginx acts as the API gateway.

---

## 1. Goals

- Three independent services: **User**, **Group**, **Expense**
- Each service owns its own database (no shared tables, no cross-DB joins)
- Services talk to each other over REST
- A single entry point through an **Nginx** gateway
- Everything runs with **Docker Compose**

---

## 2. Tech Stack

| Layer            | Choice                                  |
|------------------|-----------------------------------------|
| Language         | Java 21                                 |
| Framework        | Spring Boot 3.x (Web, Data JPA, Validation) |
| Inter-service    | Spring `RestClient`                     |
| Database         | PostgreSQL (one instance per service)   |
| Gateway          | Nginx (reverse proxy)                   |
| Build            | Maven                                   |
| Containers       | Docker + Docker Compose                 |
| API testing      | Postman / curl                          |

---

## 3. Architecture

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

Inter-service calls:
  Group   ──► User    (does this user exist?)
  Expense ──► Group   (are these users members of the group?)
  Expense ──► User    (resolve user IDs to names for balances)
```

**Rule:** services store only IDs from other services (e.g. `user_id`, `group_id`), never copies of names or emails.

---

## 4. Services

### 4.1 User Service (port 8081, `users_db`)

**Responsibility:** user accounts.

**Table: `users`**
| Column     | Type         | Notes          |
|------------|--------------|----------------|
| id         | BIGSERIAL PK |                |
| name       | VARCHAR(100) | not null       |
| email      | VARCHAR(150) | unique         |
| created_at | TIMESTAMP    | default now()  |

**Endpoints**
| Method | Path                      | Description                 |
|--------|---------------------------|-----------------------------|
| POST   | `/api/users`              | Create a user               |
| GET    | `/api/users/{id}`         | Get one user                |
| GET    | `/api/users?ids=1,2,3`    | Get many users (batch)      |
| GET    | `/api/users/{id}/exists`  | Returns `true/false`        |

**Calls:** none.

---

### 4.2 Group Service (port 8082, `groups_db`)

**Responsibility:** groups and their members.

**Table: `groups`**
| Column     | Type         | Notes         |
|------------|--------------|---------------|
| id         | BIGSERIAL PK |               |
| name       | VARCHAR(100) | not null      |
| created_by | BIGINT       | user ID       |
| created_at | TIMESTAMP    | default now() |

**Table: `group_members`**
| Column   | Type   | Notes                       |
|----------|--------|-----------------------------|
| group_id | BIGINT | FK → groups.id              |
| user_id  | BIGINT | user ID (from User service) |
| PK       |        | (group_id, user_id)         |

**Endpoints**
| Method | Path                               | Description              |
|--------|------------------------------------|--------------------------|
| POST   | `/api/groups`                      | Create a group           |
| GET    | `/api/groups/{id}`                 | Get a group              |
| POST   | `/api/groups/{id}/members`         | Add a member `{userId}`  |
| GET    | `/api/groups/{id}/members`         | List member user IDs     |
| DELETE | `/api/groups/{id}/members/{userId}`| Remove a member          |

**Calls:**
- `GET user-service/api/users/{id}/exists` before adding a member or creating a group

---

### 4.3 Expense Service (port 8083, `expenses_db`)

**Responsibility:** expenses, splits, settlements, balances.

**Table: `expenses`**
| Column      | Type          | Notes         |
|-------------|---------------|---------------|
| id          | BIGSERIAL PK  |               |
| group_id    | BIGINT        | group ID      |
| paid_by     | BIGINT        | user ID       |
| amount      | NUMERIC(12,2) | > 0           |
| description | VARCHAR(255)  |               |
| created_at  | TIMESTAMP     | default now() |

**Table: `expense_splits`**
| Column     | Type          | Notes            |
|------------|---------------|------------------|
| id         | BIGSERIAL PK  |                  |
| expense_id | BIGINT        | FK → expenses.id |
| user_id    | BIGINT        | user ID          |
| share      | NUMERIC(12,2) | amount owed      |

**Table: `settlements`**
| Column     | Type          | Notes         |
|------------|---------------|---------------|
| id         | BIGSERIAL PK  |               |
| group_id   | BIGINT        |               |
| from_user  | BIGINT        | payer         |
| to_user    | BIGINT        | receiver      |
| amount     | NUMERIC(12,2) |               |
| created_at | TIMESTAMP     | default now() |

**Endpoints**
| Method | Path                                         | Description                    |
|--------|----------------------------------------------|--------------------------------|
| POST   | `/api/expenses`                              | Add an expense (equal split)   |
| GET    | `/api/expenses/groups/{groupId}`             | List expenses for a group      |
| GET    | `/api/expenses/groups/{groupId}/balances`    | Net balance per user           |
| GET    | `/api/expenses/groups/{groupId}/simplify`    | Minimal list of who pays whom  |
| POST   | `/api/settlements`                           | Record a payment               |

**Calls:**
- `GET group-service/api/groups/{id}/members` to validate the payer and participants
- `GET user-service/api/users?ids=...` to attach names to balances

---

## 5. Key Flows

### 5.1 Add Expense
1. The client sends `POST /api/expenses`:
   ```json
   { "groupId": 1, "paidBy": 10, "amount": 900, "description": "Dinner", "participants": [10, 11, 12] }
   ```
2. Nginx forwards the request to the Expense service.
3. The Expense service calls the Group service for the member list.
4. If any participant or the payer is not a member, it returns `400 Bad Request`.
5. Otherwise it saves the expense plus 3 splits of ₹300 each, inside one DB transaction.
6. It returns `201 Created`.

### 5.2 Get Balances
1. For each user: `balance = total paid − total share + settlements sent − settlements received`
2. The Expense service batch-fetches names from the User service.
3. Example response:
   ```json
   [ { "userId": 10, "name": "Asha", "balance": 600.00 },
     { "userId": 11, "name": "Ravi", "balance": -300.00 } ]
   ```
   A positive balance means the user is owed money; a negative balance means the user owes money.

### 5.3 Simplify Debts (greedy)
1. Compute net balances.
2. Split users into creditors (> 0) and debtors (< 0).
3. Match the biggest debtor with the biggest creditor and transfer `min(|debt|, credit)`.
4. Repeat until all balances are 0.
5. Return a list like `[ { from: 11, to: 10, amount: 300 } ]`.

### 5.4 Settle Up
- `POST /api/settlements` records a payment. Expenses are never modified.

---

## 6. Inter-Service Communication (Spring Boot)

Use `RestClient` with base URLs from config:

```yaml
# expense-service application.yml
services:
  group-url: http://group-service:8082
  user-url: http://user-service:8081
```

```java
@Configuration
public class ClientConfig {
    @Bean
    RestClient groupClient(@Value("${services.group-url}") String url) {
        return RestClient.builder().baseUrl(url).build();
    }
}

@Service
@RequiredArgsConstructor
public class GroupClient {
    private final RestClient groupClient;

    public List<Long> getMemberIds(Long groupId) {
        return groupClient.get()
                .uri("/api/groups/{id}/members", groupId)
                .retrieve()
                .body(new ParameterizedTypeReference<List<Long>>() {});
    }
}
```

**Error handling:** if a downstream service is unreachable, return `503 Service Unavailable` with a clear message. Handle this in a `@RestControllerAdvice`.

---

## 7. Nginx Gateway

`gateway/nginx.conf`
```nginx
events {}

http {
    upstream user_service    { server user-service:8081; }
    upstream group_service   { server group-service:8082; }
    upstream expense_service { server expense-service:8083; }

    server {
        listen 80;

        location /api/users/       { proxy_pass http://user_service; }
        location /api/groups/      { proxy_pass http://group_service; }
        location /api/expenses/    { proxy_pass http://expense_service; }
        location /api/settlements  { proxy_pass http://expense_service; }

        location = /api/users      { proxy_pass http://user_service; }
        location = /api/groups     { proxy_pass http://group_service; }
        location = /api/expenses   { proxy_pass http://expense_service; }
    }
}
```

Services talk to each other **directly** (by container name), not through Nginx. Nginx is only for external clients.

---

## 8. Project Structure

```
expense-splitter/
├── docker-compose.yml
├── gateway/
│   └── nginx.conf
├── user-service/
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/main/java/com/splitter/user/
│       ├── controller/  service/  repository/  entity/  dto/
├── group-service/
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/main/java/com/splitter/group/
│       ├── controller/  service/  repository/  entity/  dto/  client/
└── expense-service/
    ├── Dockerfile
    ├── pom.xml
    └── src/main/java/com/splitter/expense/
        ├── controller/  service/  repository/  entity/  dto/  client/
```

**Dockerfile (same for each service)**
```dockerfile
FROM eclipse-temurin:21-jre
COPY target/*.jar app.jar
ENTRYPOINT ["java", "-jar", "/app.jar"]
```

---

## 9. Docker Compose

```yaml
services:
  users-db:
    image: postgres:16
    environment: { POSTGRES_DB: users_db, POSTGRES_USER: app, POSTGRES_PASSWORD: app }
  groups-db:
    image: postgres:16
    environment: { POSTGRES_DB: groups_db, POSTGRES_USER: app, POSTGRES_PASSWORD: app }
  expenses-db:
    image: postgres:16
    environment: { POSTGRES_DB: expenses_db, POSTGRES_USER: app, POSTGRES_PASSWORD: app }

  user-service:
    build: ./user-service
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://users-db:5432/users_db
      SPRING_DATASOURCE_USERNAME: app
      SPRING_DATASOURCE_PASSWORD: app
    depends_on: [users-db]

  group-service:
    build: ./group-service
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://groups-db:5432/groups_db
      SPRING_DATASOURCE_USERNAME: app
      SPRING_DATASOURCE_PASSWORD: app
      SERVICES_USER_URL: http://user-service:8081
    depends_on: [groups-db, user-service]

  expense-service:
    build: ./expense-service
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://expenses-db:5432/expenses_db
      SPRING_DATASOURCE_USERNAME: app
      SPRING_DATASOURCE_PASSWORD: app
      SERVICES_USER_URL: http://user-service:8081
      SERVICES_GROUP_URL: http://group-service:8082
    depends_on: [expenses-db, user-service, group-service]

  gateway:
    image: nginx:alpine
    volumes: ["./gateway/nginx.conf:/etc/nginx/nginx.conf:ro"]
    ports: ["80:80"]
    depends_on: [user-service, group-service, expense-service]
```

Set `server.port` in each service's `application.yml` (8081 / 8082 / 8083) and `spring.jpa.hibernate.ddl-auto=update` for development.

---

## 10. Build Phases

### Phase 1 — User Service
- [ ] Generate the project (Spring Initializr: Web, JPA, PostgreSQL, Validation, Lombok)
- [ ] Add the `User` entity, repository, service, controller
- [ ] Add the batch `GET /api/users?ids=` and `/exists` endpoints
- [ ] Test with Postman

### Phase 2 — Group Service
- [ ] Add the `Group` and `GroupMember` entities
- [ ] Add a `UserClient` using `RestClient`
- [ ] Validate users before adding members
- [ ] Test with the User service running

### Phase 3 — Expense Service (CRUD)
- [ ] Add the `Expense`, `ExpenseSplit`, and `Settlement` entities
- [ ] Add a `GroupClient` and validate members on expense creation
- [ ] Implement equal splitting (watch rounding: give any leftover paisa to the payer)

### Phase 4 — Balances & Simplify
- [ ] Implement the balance calculation
- [ ] Implement the greedy debt simplification
- [ ] Add a `UserClient` to attach names

### Phase 5 — Gateway & Docker
- [ ] Add a Dockerfile per service
- [ ] Add `nginx.conf`
- [ ] Write `docker-compose.yml`
- [ ] Run end-to-end through `http://localhost/api/...`

### Phase 6 — Polish
- [ ] Add global exception handling (400, 404, 503)
- [ ] Add a Postman collection for the demo
- [ ] Write a README with an architecture diagram and API list

---

## 11. Demo Script

1. Create 3 users: Asha, Ravi, Meera
2. Create a group "Goa Trip" and add all three
3. Asha pays ₹900 for dinner, split 3 ways
4. Ravi pays ₹300 for a cab, split 3 ways
5. `GET balances`: Asha +500, Ravi −100, Meera −400
6. `GET simplify`: Meera → Asha ₹400, Ravi → Asha ₹100
7. Record that Meera paid ₹400, then check balances again
8. Try adding an expense with a non-member to show the inter-service validation failing

---

## 12. Stretch Goals (optional)

- Notification service + RabbitMQ (`ExpenseAdded` event)
- JWT auth, validated at Nginx or in each service
- Unequal splits (exact amounts / percentages)
- Resilience4j circuit breaker on inter-service calls
- Flyway migrations instead of `ddl-auto`