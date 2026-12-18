# Clinic Appointment & Billing API

Backend for a small clinic or salon that currently books appointments on paper or WhatsApp.
Customers pick a service, see real available slots and book one. Staff complete visits, an invoice
is issued automatically, and the admin sees daily revenue.

**Stack:** Java 17, Spring Boot 3.3, Spring Security (JWT), Spring Data JPA / Hibernate, PostgreSQL,
Flyway, springdoc OpenAPI (Swagger), JUnit 5, Mockito, Docker, GitHub Actions.

## Run it

```bash
docker compose up --build
```

- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health
- First admin (created on startup from env): `admin@clinic.local` / `Admin@12345`
  (change with `ADMIN_EMAIL`, `ADMIN_PASSWORD`, and set a real `JWT_SECRET` in production).

Without Docker: start PostgreSQL, set `DB_URL`, `DB_USER`, `DB_PASSWORD`, then `mvn spring-boot:run`.
Run the tests with `mvn verify`.

## Roles

| Role | Can do |
|---|---|
| ADMIN | Create services and staff, set working hours, complete visits, mark invoices paid, view reports |
| STAFF | Complete their own visits, mark invoices paid |
| CUSTOMER | Register, view slots, book, cancel, see their appointments and invoices |

## API overview

| Method | Path | Who | Purpose |
|---|---|---|---|
| POST | `/api/auth/register` | public | Register a customer, returns JWT |
| POST | `/api/auth/login` | public | Log in, returns JWT |
| GET / POST | `/api/services` | any / ADMIN | List / create services |
| GET / POST | `/api/staff` | any / ADMIN | List / create staff |
| PUT | `/api/staff/{id}/working-hours` | ADMIN | Replace weekly working hours |
| GET | `/api/slots?staffId&serviceId&date=YYYY-MM-DD` | any | Available slots for a day |
| POST | `/api/appointments` | CUSTOMER | Book a slot |
| GET | `/api/appointments/my` | any | My appointments |
| PATCH | `/api/appointments/{id}/cancel` | owner / ADMIN | Cancel |
| PATCH | `/api/appointments/{id}/complete` | STAFF / ADMIN | Complete and issue invoice |
| GET | `/api/appointments/{id}/invoice` | owner / staff / ADMIN | View invoice |
| PATCH | `/api/invoices/{id}/pay` | STAFF / ADMIN | Mark invoice paid |
| GET | `/api/reports/daily?date=` | ADMIN | Paid invoices and revenue for a day |

### Quick walkthrough

```bash
# 1. Log in as admin
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"admin@clinic.local","password":"Admin@12345"}' | jq -r .token)

# 2. Create a service and a staff member, then set Monday working hours
curl -X POST localhost:8080/api/services -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"Consultation","durationMinutes":30,"price":500}'
curl -X POST localhost:8080/api/staff -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"Dr. Rao","email":"rao@clinic.local","password":"Doctor@123"}'
curl -X PUT localhost:8080/api/staff/2/working-hours -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"hours":[{"dayOfWeek":1,"startTime":"09:00","endTime":"13:00"}]}'

# 3. Register a customer, look at slots for a Monday, and book one
curl -X POST localhost:8080/api/auth/register -H 'Content-Type: application/json' \
  -d '{"name":"Asha","email":"asha@example.com","password":"Customer@123"}'
curl "localhost:8080/api/slots?staffId=2&serviceId=1&date=2026-12-21" -H "Authorization: Bearer <customer token>"
curl -X POST localhost:8080/api/appointments -H "Authorization: Bearer <customer token>" \
  -H 'Content-Type: application/json' -d '{"staffId":2,"serviceId":1,"startTime":"2026-12-21T04:00:00Z"}'
```

Booking the same slot twice returns `409 Conflict`.

## Design decisions

**Modular monolith, not microservices.** One team and one database, with clear packages
(`web`, `service`, `repository`, `domain`, `security`). Microservices would add network failure
modes without a scaling problem to justify them. Scheduling, billing and reporting are already
separated by service class, so they can be extracted later.

**Double-booking protection in three layers.**
1. `SELECT ... FOR UPDATE` on the staff row, so concurrent bookings for one person run one at a time.
2. An overlap query over `BOOKED` appointments, which also catches bookings of different lengths.
3. A partial unique index `(staff_id, start_time) WHERE status = 'BOOKED'` as the last line of defence;
   a violation is translated to `409 Conflict`.

**Time zones.** Working hours are stored as local clinic time (`clinic.timezone`); appointments are
stored and returned as UTC instants. Slots are generated per day in the clinic zone, which keeps
daylight-saving changes correct.

**Slots are generated, not stored.** A slot is derived from working hours and the service duration,
and booked slots are filtered out. This avoids millions of pre-created rows and stale data.

**Money is `BigDecimal`.** Tax is computed with `HALF_UP` rounding to 2 places and stored on the
invoice, so past invoices never change when the tax rate does.

**Stateless JWT security.** The filter validates the token and loads the user on each request.
Public registration only creates `CUSTOMER`; staff and admin accounts are created by an admin.
Method-level `@PreAuthorize` enforces roles, and the service layer checks ownership.

**One error format.** `GlobalExceptionHandler` returns the same JSON shape for validation errors,
conflicts, not-found, auth failures and unexpected errors.

**Schema ownership.** Flyway migrations create the schema, and Hibernate only validates it
(`ddl-auto: validate`).

## Project layout

```
src/main/java/com/radhika/clinic
  config/       security, OpenAPI, properties, admin bootstrap
  security/     JWT service, filter, user details
  domain/       JPA entities and enums
  repository/   Spring Data repositories
  service/      booking, slots, billing, reports, reminder job
  web/          REST controllers and error handler
  dto/          request and response records
src/main/resources/db/migration   Flyway SQL
```

## Roadmap

- Integration tests with Testcontainers (PostgreSQL), including a concurrent double-booking test
- Real email or SMS in `ReminderJob`, with ShedLock for multi-instance runs
- PDF invoices, Redis cache for slot lookups, rate limiting on auth endpoints
