-- =============================================================================
-- EGWallet — Migration V1 : Schéma complet
-- =============================================================================

-- ============================================================
-- USERS
-- ============================================================
CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    first_name    VARCHAR(50)  NOT NULL,
    last_name     VARCHAR(50)  NOT NULL,
    email         VARCHAR(100) NOT NULL UNIQUE,
    phone         VARCHAR(20),
    password_hash VARCHAR(255) NOT NULL,
    avatar_url    VARCHAR(500),
    currency      VARCHAR(5)   NOT NULL DEFAULT 'XAF',
    language      VARCHAR(5)   NOT NULL DEFAULT 'fr',
    theme         VARCHAR(10)  NOT NULL DEFAULT 'DARK'
                  CHECK (theme IN ('DARK','LIGHT','SYSTEM')),
    role          VARCHAR(20)  NOT NULL DEFAULT 'USER'
                  CHECK (role IN ('USER','ADMIN')),
    is_active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMP    NOT NULL DEFAULT NOW(),
    deleted_at    TIMESTAMP
);
CREATE INDEX idx_users_email ON users(email);

-- ============================================================
-- REFRESH TOKENS
-- ============================================================
CREATE TABLE refresh_tokens (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token       VARCHAR(255) NOT NULL UNIQUE,
    expires_at  TIMESTAMP    NOT NULL,
    is_revoked  BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_refresh_tokens_user ON refresh_tokens(user_id);

-- ============================================================
-- OTP CODES
-- ============================================================
CREATE TABLE otp_codes (
    id          BIGSERIAL PRIMARY KEY,
    email       VARCHAR(100) NOT NULL,
    code        VARCHAR(6)   NOT NULL,
    expires_at  TIMESTAMP    NOT NULL,
    is_used     BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_otp_codes_email ON otp_codes(email);

-- ============================================================
-- DEVICE TOKENS (FCM)
-- ============================================================
CREATE TABLE device_tokens (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    fcm_token   VARCHAR(500) NOT NULL,
    device_type VARCHAR(10)  NOT NULL DEFAULT 'ANDROID'
                CHECK (device_type IN ('ANDROID','IOS')),
    updated_at  TIMESTAMP    NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_device_tokens_user ON device_tokens(user_id);

-- ============================================================
-- ACCOUNTS
-- ============================================================
CREATE TABLE accounts (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name            VARCHAR(100)  NOT NULL,
    type            VARCHAR(20)   NOT NULL
                    CHECK (type IN ('CASH','ORANGE_MONEY','MTN_MONEY','WAVE','BANK','OTHER')),
    initial_balance DECIMAL(19,4) NOT NULL DEFAULT 0,
    color           VARCHAR(7)    NOT NULL DEFAULT '#D4AF37',
    icon            VARCHAR(50),
    is_default      BOOLEAN       NOT NULL DEFAULT FALSE,
    is_archived     BOOLEAN       NOT NULL DEFAULT FALSE,
    currency        VARCHAR(5)    NOT NULL DEFAULT 'XAF',
    created_at      TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP     NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_accounts_user ON accounts(user_id);

-- ============================================================
-- CATEGORIES
-- ============================================================
CREATE TABLE categories (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       REFERENCES users(id) ON DELETE CASCADE,
    name        VARCHAR(100) NOT NULL,
    icon        VARCHAR(50)  NOT NULL,
    color       VARCHAR(7)   NOT NULL,
    type        VARCHAR(10)  NOT NULL CHECK (type IN ('INCOME','EXPENSE')),
    is_default  BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_categories_user ON categories(user_id);
CREATE INDEX idx_categories_type ON categories(type);

-- Catégories globales INCOME (id 1 à 7)
INSERT INTO categories (user_id, name, icon, color, type, is_default) VALUES
(NULL, 'Salaire',       'briefcase',    '#4CAF50', 'INCOME', TRUE),  -- id=1
(NULL, 'Business',      'chart-line',   '#2196F3', 'INCOME', TRUE),  -- id=2
(NULL, 'Freelance',     'laptop',       '#9C27B0', 'INCOME', TRUE),  -- id=3
(NULL, 'Bonus',         'star',         '#FF9800', 'INCOME', TRUE),  -- id=4
(NULL, 'Remboursement', 'arrow-left',   '#00BCD4', 'INCOME', TRUE),  -- id=5
(NULL, 'Épargne',       'piggy-bank',   '#8BC34A', 'INCOME', TRUE),  -- id=6  ← utilisé par GoalService
(NULL, 'Autre revenu',  'plus-circle',  '#607D8B', 'INCOME', TRUE);  -- id=7

-- Catégories globales EXPENSE (id 8 à 19)
INSERT INTO categories (user_id, name, icon, color, type, is_default) VALUES
(NULL, 'Logement',       'home',            '#FFC107', 'EXPENSE', TRUE),  -- id=8
(NULL, 'Alimentation',   'shopping-bag',    '#2196F3', 'EXPENSE', TRUE),  -- id=9
(NULL, 'Transport',      'car',             '#4CAF50', 'EXPENSE', TRUE),  -- id=10
(NULL, 'Santé',          'heart',           '#F44336', 'EXPENSE', TRUE),  -- id=11
(NULL, 'Éducation',      'book',            '#9C27B0', 'EXPENSE', TRUE),  -- id=12
(NULL, 'Abonnements',    'repeat',          '#FF9800', 'EXPENSE', TRUE),  -- id=13
(NULL, 'Eau/Électricité','zap',             '#00BCD4', 'EXPENSE', TRUE),  -- id=14
(NULL, 'Famille',        'users',           '#E91E63', 'EXPENSE', TRUE),  -- id=15
(NULL, 'Loisirs',        'smile',           '#8BC34A', 'EXPENSE', TRUE),  -- id=16
(NULL, 'Vêtements',      'shirt',           '#FF5722', 'EXPENSE', TRUE),  -- id=17
(NULL, 'Communication',  'phone',           '#607D8B', 'EXPENSE', TRUE),  -- id=18
(NULL, 'Autre dépense',  'more-horizontal', '#9E9E9E', 'EXPENSE', TRUE);  -- id=19

-- ============================================================
-- TRANSACTIONS
-- ============================================================
CREATE TABLE transactions (
    id                     BIGSERIAL PRIMARY KEY,
    user_id                BIGINT        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    account_id             BIGINT        NOT NULL REFERENCES accounts(id),
    category_id            BIGINT        REFERENCES categories(id),
    type                   VARCHAR(15)   NOT NULL
                           CHECK (type IN ('INCOME','EXPENSE','TRANSFER')),
    amount                 DECIMAL(19,4) NOT NULL CHECK (amount > 0),
    description            VARCHAR(255)  NOT NULL,
    notes                  VARCHAR(500),
    date                   DATE          NOT NULL,
    transfer_to_account_id BIGINT        REFERENCES accounts(id),
    created_at             TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMP     NOT NULL DEFAULT NOW(),
    deleted_at             TIMESTAMP
);
CREATE INDEX idx_transactions_user_date ON transactions(user_id, date);
CREATE INDEX idx_transactions_account   ON transactions(account_id);
CREATE INDEX idx_transactions_category  ON transactions(category_id);
CREATE INDEX idx_transactions_type      ON transactions(type);

-- ============================================================
-- BUDGETS
-- ============================================================
CREATE TABLE budgets (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    category_id     BIGINT        NOT NULL REFERENCES categories(id),
    limit_amount    DECIMAL(19,4) NOT NULL CHECK (limit_amount > 0),
    period          VARCHAR(10)   NOT NULL CHECK (period IN ('WEEKLY','MONTHLY','YEARLY')),
    alert_threshold INT           NOT NULL DEFAULT 80
                    CHECK (alert_threshold BETWEEN 1 AND 100),
    start_date      DATE          NOT NULL,
    end_date        DATE          NOT NULL CHECK (end_date > start_date),
    created_at      TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP     NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_budgets_user     ON budgets(user_id);
CREATE INDEX idx_budgets_category ON budgets(category_id);

-- ============================================================
-- GOALS
-- ============================================================
CREATE TABLE goals (
    id                BIGSERIAL PRIMARY KEY,
    user_id           BIGINT        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name              VARCHAR(100)  NOT NULL,
    icon              VARCHAR(50),
    color             VARCHAR(7),
    target_amount     DECIMAL(19,4) NOT NULL CHECK (target_amount > 0),
    current_amount    DECIMAL(19,4) NOT NULL DEFAULT 0 CHECK (current_amount >= 0),
    initial_amount    DECIMAL(19,4) NOT NULL DEFAULT 0 CHECK (initial_amount >= 0),
    deadline          DATE          NOT NULL,
    description       VARCHAR(500),
    linked_account_id BIGINT        REFERENCES accounts(id),
    status            VARCHAR(15)   NOT NULL DEFAULT 'IN_PROGRESS'
                      CHECK (status IN ('IN_PROGRESS','ACHIEVED','CANCELLED')),
    created_at        TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMP     NOT NULL DEFAULT NOW(),
    deleted_at        TIMESTAMP
);
CREATE INDEX idx_goals_user   ON goals(user_id);
CREATE INDEX idx_goals_status ON goals(status);

-- ============================================================
-- GOAL CONTRIBUTIONS
-- ============================================================
CREATE TABLE goal_contributions (
    id          BIGSERIAL PRIMARY KEY,
    goal_id     BIGINT        NOT NULL REFERENCES goals(id) ON DELETE CASCADE,
    amount      DECIMAL(19,4) NOT NULL CHECK (amount > 0),
    date        DATE          NOT NULL,
    note        VARCHAR(255),
    created_at  TIMESTAMP     NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_goal_contributions_goal ON goal_contributions(goal_id);

-- ============================================================
-- DEBTS (fusionne emprunts + prêts)
-- ============================================================
CREATE TABLE debts (
    id               BIGSERIAL PRIMARY KEY,
    user_id          BIGINT        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    contact_name     VARCHAR(100)  NOT NULL,
    contact_phone    VARCHAR(20),
    type             VARCHAR(10)   NOT NULL CHECK (type IN ('BORROWED','LENT')),
    total_amount     DECIMAL(19,4) NOT NULL CHECK (total_amount > 0),
    remaining_amount DECIMAL(19,4) NOT NULL CHECK (remaining_amount >= 0),
    due_date         DATE,
    description      VARCHAR(500),
    status           VARCHAR(10)   NOT NULL DEFAULT 'PENDING'
                     CHECK (status IN ('PENDING','PARTIAL','PAID')),
    account_id       BIGINT        REFERENCES accounts(id),
    created_at       TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMP     NOT NULL DEFAULT NOW(),
    deleted_at       TIMESTAMP
);
CREATE INDEX idx_debts_user   ON debts(user_id);
CREATE INDEX idx_debts_status ON debts(status);

-- ============================================================
-- DEBT REPAYMENTS
-- ============================================================
CREATE TABLE debt_repayments (
    id          BIGSERIAL PRIMARY KEY,
    debt_id     BIGINT        NOT NULL REFERENCES debts(id) ON DELETE CASCADE,
    amount      DECIMAL(19,4) NOT NULL CHECK (amount > 0),
    date        DATE          NOT NULL,
    note        VARCHAR(255),
    created_at  TIMESTAMP     NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_debt_repayments_debt ON debt_repayments(debt_id);

-- ============================================================
-- NOTIFICATIONS
-- ============================================================
CREATE TABLE notifications (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type        VARCHAR(30)  NOT NULL,
    title       VARCHAR(150) NOT NULL,
    message     VARCHAR(500) NOT NULL,
    is_read     BOOLEAN      NOT NULL DEFAULT FALSE,
    metadata    TEXT,
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_notifications_user    ON notifications(user_id);
CREATE INDEX idx_notifications_is_read ON notifications(is_read);

-- ============================================================
-- SUBSCRIPTIONS
-- ============================================================
CREATE TABLE subscriptions (
    id                BIGSERIAL PRIMARY KEY,
    user_id           BIGINT      NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    plan              VARCHAR(10) NOT NULL DEFAULT 'FREE'
                      CHECK (plan IN ('FREE','PREMIUM')),
    status            VARCHAR(15) NOT NULL DEFAULT 'ACTIVE'
                      CHECK (status IN ('ACTIVE','EXPIRED','CANCELLED')),
    start_date        DATE,
    end_date          DATE,
    payment_method    VARCHAR(20),
    payment_reference VARCHAR(100),
    created_at        TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMP   NOT NULL DEFAULT NOW()
);

-- ============================================================
-- PAYMENT TRANSACTIONS
-- ============================================================
CREATE TABLE payment_transactions (
    id                BIGSERIAL PRIMARY KEY,
    user_id           BIGINT        NOT NULL REFERENCES users(id),
    subscription_id   BIGINT        REFERENCES subscriptions(id),
    gateway           VARCHAR(20)   NOT NULL CHECK (gateway IN ('CAMPAY','NOTCHPAY')),
    gateway_reference VARCHAR(100),
    amount            DECIMAL(19,4) NOT NULL,
    currency          VARCHAR(5)    NOT NULL DEFAULT 'XAF',
    phone             VARCHAR(20)   NOT NULL,
    duration_months   INT           NOT NULL DEFAULT 1,
    status            VARCHAR(20)   NOT NULL DEFAULT 'PENDING'
                      CHECK (status IN ('PENDING','SUCCESS','FAILED','CANCELLED')),
    operator          VARCHAR(10)   CHECK (operator IN ('ORANGE','MTN')),
    failure_reason    VARCHAR(255),
    created_at        TIMESTAMP     NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMP     NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_payment_transactions_user ON payment_transactions(user_id);

-- ============================================================
-- AUDIT LOGS
-- ============================================================
CREATE TABLE audit_logs (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       REFERENCES users(id),
    action      VARCHAR(100) NOT NULL,
    entity_type VARCHAR(50),
    entity_id   BIGINT,
    ip_address  VARCHAR(45),
    details     TEXT,
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_audit_logs_user ON audit_logs(user_id);
