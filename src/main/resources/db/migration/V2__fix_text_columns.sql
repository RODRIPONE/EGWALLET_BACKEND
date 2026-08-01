-- ═══════════════════════════════════════════════════════════════
-- V2 : Fix colonnes TEXT pour corriger l'erreur lower(bytea)
-- Hibernate 7 + PostgreSQL : VARCHAR mappé en bytea → caster en TEXT
-- ═══════════════════════════════════════════════════════════════

-- Table transactions
ALTER TABLE public.transactions
    ALTER COLUMN description TYPE TEXT USING description::TEXT,
    ALTER COLUMN notes       TYPE TEXT USING notes::TEXT;

-- Table debts
ALTER TABLE public.debts
    ALTER COLUMN contact_name  TYPE TEXT USING contact_name::TEXT,
    ALTER COLUMN contact_phone TYPE TEXT USING contact_phone::TEXT,
    ALTER COLUMN description   TYPE TEXT USING description::TEXT;

-- Table goals (précaution)
ALTER TABLE public.goals
    ALTER COLUMN name        TYPE TEXT USING name::TEXT,
    ALTER COLUMN description TYPE TEXT USING description::TEXT;

-- Table categories
ALTER TABLE public.categories
    ALTER COLUMN name TYPE TEXT USING name::TEXT;
