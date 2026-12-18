CREATE TABLE users (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    email       VARCHAR(150) NOT NULL UNIQUE,
    password    VARCHAR(100) NOT NULL,
    role        VARCHAR(20)  NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE clinic_services (
    id                BIGSERIAL PRIMARY KEY,
    name              VARCHAR(100)   NOT NULL,
    duration_minutes  INT            NOT NULL CHECK (duration_minutes > 0),
    price             NUMERIC(10, 2) NOT NULL CHECK (price >= 0),
    active            BOOLEAN        NOT NULL DEFAULT TRUE
);

CREATE TABLE working_hours (
    id           BIGSERIAL PRIMARY KEY,
    staff_id     BIGINT   NOT NULL REFERENCES users (id),
    day_of_week  SMALLINT NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    start_time   TIME     NOT NULL,
    end_time     TIME     NOT NULL,
    CHECK (start_time < end_time)
);
CREATE INDEX idx_working_hours_staff_day ON working_hours (staff_id, day_of_week);

CREATE TABLE appointments (
    id             BIGSERIAL PRIMARY KEY,
    customer_id    BIGINT      NOT NULL REFERENCES users (id),
    staff_id       BIGINT      NOT NULL REFERENCES users (id),
    service_id     BIGINT      NOT NULL REFERENCES clinic_services (id),
    start_time     TIMESTAMPTZ NOT NULL,
    end_time       TIMESTAMPTZ NOT NULL,
    status         VARCHAR(20) NOT NULL,
    reminder_sent  BOOLEAN     NOT NULL DEFAULT FALSE,
    version        BIGINT      NOT NULL DEFAULT 0,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (start_time < end_time)
);
-- Last line of defence against double booking: one active booking per staff per start time.
CREATE UNIQUE INDEX uq_active_booking_per_staff_start
    ON appointments (staff_id, start_time) WHERE status = 'BOOKED';
CREATE INDEX idx_appointments_staff_time ON appointments (staff_id, start_time);
CREATE INDEX idx_appointments_customer ON appointments (customer_id, start_time DESC);

CREATE TABLE invoices (
    id              BIGSERIAL PRIMARY KEY,
    appointment_id  BIGINT         NOT NULL UNIQUE REFERENCES appointments (id),
    amount          NUMERIC(10, 2) NOT NULL,
    tax             NUMERIC(10, 2) NOT NULL,
    total           NUMERIC(10, 2) NOT NULL,
    status          VARCHAR(20)    NOT NULL,
    issued_at       TIMESTAMPTZ    NOT NULL DEFAULT now(),
    paid_at         TIMESTAMPTZ
);
CREATE INDEX idx_invoices_paid_at ON invoices (paid_at) WHERE status = 'PAID';
