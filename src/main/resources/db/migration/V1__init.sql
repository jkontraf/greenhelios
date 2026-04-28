CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255),
    first_name VARCHAR(100),
    last_name VARCHAR(100),
    role VARCHAR(50) NOT NULL DEFAULT 'USER',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    currency VARCHAR(50),
    language VARCHAR(50),
    timezone VARCHAR(100),
    date_format VARCHAR(20),
    email_product_updates BOOLEAN NOT NULL DEFAULT TRUE,
    email_security_alerts BOOLEAN NOT NULL DEFAULT FALSE,
    email_billing_reports BOOLEAN NOT NULL DEFAULT TRUE,
    email_task_reminders BOOLEAN NOT NULL DEFAULT FALSE,
    push_direct_messages BOOLEAN NOT NULL DEFAULT TRUE,
    push_mentions BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS properties (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    location VARCHAR(255) NOT NULL,
    category VARCHAR(100),
    area VARCHAR(100),
    status VARCHAR(50),
    revenue NUMERIC(19,4) DEFAULT 0,
    energy_class VARCHAR(10),
    bedrooms INTEGER,
    bathrooms INTEGER,
    occupants INTEGER,
    image_class VARCHAR(100),
    date_from DATE,
    date_to DATE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS incomes (
    id BIGSERIAL PRIMARY KEY,
    amount NUMERIC(19,4) NOT NULL,
    date DATE NOT NULL,
    description VARCHAR(500),
    property_id BIGINT NOT NULL REFERENCES properties(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS expenses (
    id BIGSERIAL PRIMARY KEY,
    category VARCHAR(100) NOT NULL,
    amount NUMERIC(19,4) NOT NULL,
    date DATE NOT NULL,
    description VARCHAR(500),
    property_id BIGINT NOT NULL REFERENCES properties(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS notifications (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    icon_class VARCHAR(100) NOT NULL,
    icon_symbol VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE
);
