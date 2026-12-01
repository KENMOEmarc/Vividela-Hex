-- Baseline schema (structure only, no data), aligned with the JPA entities
-- so that ddl-auto: validate passes. Later changes go into V2__, V3__, ...

CREATE TABLE users
(
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    role           VARCHAR(255) NOT NULL,
    first_name     VARCHAR(255) NOT NULL,
    last_name      VARCHAR(255) NOT NULL,
    user_name      VARCHAR(50)  NOT NULL UNIQUE,
    email          VARCHAR(255) NOT NULL UNIQUE,
    phone          VARCHAR(255) UNIQUE,
    password       VARCHAR(255) NOT NULL,
    loyalty_points INT,
    is_active      BIT(1)       NOT NULL
);

CREATE TABLE service_prices
(
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    clothing_type VARCHAR(255)   NOT NULL,
    service       VARCHAR(255)   NOT NULL,
    price         DECIMAL(10, 2) NOT NULL,
    active        BIT(1)         NOT NULL
);

CREATE TABLE orders
(
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    client_user_id       BIGINT         NOT NULL,
    deposit_date         DATE           NOT NULL,
    expected_delivery_date DATE,
    delivered_at         DATE,
    status               VARCHAR(255)   NOT NULL,
    payment_status       VARCHAR(255)   NOT NULL,
    notes                VARCHAR(1000),
    total_amount         DECIMAL(10, 2) NOT NULL,
    discount_amount      DECIMAL(10, 2) NOT NULL,
    created_at           TIMESTAMP(6) NULL,
    updated_at           TIMESTAMP(6) NULL,
    FOREIGN KEY (client_user_id) REFERENCES users (id)
);

CREATE TABLE articles
(
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id      BIGINT       NOT NULL,
    clothing_type VARCHAR(255) NOT NULL,
    size          VARCHAR(20),
    fabric        VARCHAR(50),
    color         VARCHAR(50),
    distinction   VARCHAR(255),
    status        VARCHAR(255) NOT NULL,
    FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE
);

CREATE TABLE article_services
(
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    article_id    BIGINT         NOT NULL,
    service       VARCHAR(255)   NOT NULL,
    applied_price DECIMAL(10, 2) NOT NULL,
    position      INT            NOT NULL,
    FOREIGN KEY (article_id) REFERENCES articles (id) ON DELETE CASCADE,
    UNIQUE (article_id, service)
);

CREATE TABLE payments
(
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id              BIGINT         NOT NULL,
    payment_method_type   VARCHAR(255),
    amount                DECIMAL(10, 2),
    payer_phone           VARCHAR(255),
    transaction_reference VARCHAR(255),
    status                VARCHAR(255),
    paid_at               TIMESTAMP(6) NULL,
    created_by            BIGINT,
    created_at            TIMESTAMP(6) NULL,
    updated_at            TIMESTAMP(6) NULL,
    FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE,
    FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL
);

CREATE TABLE products
(
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    name             VARCHAR(100)   NOT NULL UNIQUE,
    threshold_value  DECIMAL(12, 2) NOT NULL,
    measurement_unit VARCHAR(255)   NOT NULL,
    created_at       TIMESTAMP(6) NULL,
    updated_at       TIMESTAMP(6) NULL
);

CREATE TABLE stocks
(
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id       BIGINT         NOT NULL,
    current_quantity DECIMAL(12, 2) NOT NULL,
    unit_price       DECIMAL(12, 2),
    entry_date       DATE           NOT NULL,
    expiration_date  DATE,
    created_at       TIMESTAMP(6) NULL,
    updated_at       TIMESTAMP(6) NULL,
    FOREIGN KEY (product_id) REFERENCES products (id)
);

CREATE TABLE product_registrations
(
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id        BIGINT         NOT NULL,
    employee_user_id  BIGINT         NOT NULL,
    quantity          DECIMAL(12, 2) NOT NULL,
    registration_type VARCHAR(255)   NOT NULL,
    notes             VARCHAR(255),
    registered_at     TIMESTAMP(6) NULL,
    FOREIGN KEY (product_id) REFERENCES products (id),
    FOREIGN KEY (employee_user_id) REFERENCES users (id)
);

CREATE TABLE stock_movements
(
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    stock_id      BIGINT         NOT NULL,
    treatment_id  BIGINT,
    user_id       BIGINT         NOT NULL,
    quantity      DECIMAL(12, 2) NOT NULL,
    movement_type VARCHAR(255)   NOT NULL,
    notes         VARCHAR(255),
    movement_date TIMESTAMP(6) NULL,
    FOREIGN KEY (stock_id) REFERENCES stocks (id) ON DELETE CASCADE,
    FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE revoked_tokens
(
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    token      VARCHAR(512) NOT NULL UNIQUE,
    revoked_at DATETIME     NOT NULL
);

CREATE TABLE receipts
(
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id    BIGINT NOT NULL,
    receipt_url VARCHAR(255),
    created_at  TIMESTAMP(6) NULL,
    FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE
);

CREATE TABLE tickets
(
    id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT       NOT NULL,
    barcode  VARCHAR(255) NOT NULL UNIQUE,
    status   VARCHAR(255) NOT NULL,
    FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE CASCADE
);
