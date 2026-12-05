-- V12: la tarifa de publicación deja de ser un valor fijo (S/ 15) y la configura el administrador.
--
-- 1) platform_settings: una sola fila (id = 1) con el precio por publicación, si la primera publicación de
--    cada cuenta es gratis y si el administrador solo puede aprobar publicaciones pagadas. Precio 0 = publicar
--    no cuesta nada. Mientras RoomiGo está en pruebas se aprueba sin exigir el pago (decisión del 5/12/2026).
-- 2) users.free_publication_used: la cuenta ya usó su publicación gratis. Va en el usuario y no se deduce de
--    sus publicaciones porque estas se borran de verdad: borrar la gratis no da derecho a otra.
-- 3) Datos existentes: las publicaciones sin pagar pasan al nuevo precio (S/ 3) y la cuenta que nunca pagó
--    una publicación recibe gratis la más antigua que no tenga ningún intento de pago en Mercado Pago.
-- 4) payment_refunds admite el motivo publicacion_sin_costo: Mercado Pago cobró una publicación que ya no
--    tenía costo (quedó gratis mientras el propietario pagaba).

CREATE TABLE public.platform_settings (
    id smallint PRIMARY KEY,
    publication_fee numeric(10, 2) NOT NULL,
    first_publication_free boolean NOT NULL,
    approve_requires_payment boolean NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by varchar(100),
    CONSTRAINT platform_settings_single_row CHECK (id = 1),
    CONSTRAINT platform_settings_fee_check CHECK (publication_fee >= 0)
);

INSERT INTO public.platform_settings (id, publication_fee, first_publication_free, approve_requires_payment, updated_at)
VALUES (1, 3.00, true, false, now());

-- Igual que el resto de tablas desde V10: en Supabase solo el backend la lee y escribe.
ALTER TABLE public.platform_settings ENABLE ROW LEVEL SECURITY;

ALTER TABLE public.users ADD COLUMN free_publication_used boolean NOT NULL DEFAULT false;

UPDATE public.rooms SET publication_fee_amount = 3.00 WHERE publication_fee_paid = false;

-- Quien ya tiene una publicación pagada ya tuvo su primera publicación.
UPDATE public.users u SET free_publication_used = true
WHERE EXISTS (SELECT 1
              FROM public.rooms r
              JOIN public.properties p ON p.id = r.property_id
              WHERE p.owner_id = u.id AND r.publication_fee_paid);

-- Al resto se le regala la más antigua sin intentos de pago (con un intento en curso, un cobro podría llegar
-- después; esa cuenta conserva su publicación gratis para la siguiente).
WITH primera AS (
    SELECT DISTINCT ON (p.owner_id) r.id, p.owner_id
    FROM public.rooms r
    JOIN public.properties p ON p.id = r.property_id
    JOIN public.users u ON u.id = p.owner_id
    WHERE NOT u.free_publication_used
      AND NOT r.publication_fee_paid
      AND NOT EXISTS (SELECT 1 FROM public.payments pay WHERE pay.room_id = r.id)
    ORDER BY p.owner_id, r.created_at NULLS LAST, r.id
), gratis AS (
    UPDATE public.rooms r
    SET publication_fee_paid = true,
        publication_fee_amount = 0,
        payment_method = 'PRIMERA_GRATIS',
        payment_reference = NULL
    FROM primera
    WHERE r.id = primera.id
    RETURNING primera.owner_id
)
UPDATE public.users u SET free_publication_used = true FROM gratis WHERE u.id = gratis.owner_id;

ALTER TABLE public.payment_refunds DROP CONSTRAINT payment_refunds_reason_check;
ALTER TABLE public.payment_refunds ADD CONSTRAINT payment_refunds_reason_check
    CHECK (reason IN ('monto_no_coincide', 'reserva_no_vigente', 'cobro_duplicado', 'publicacion_sin_costo'));
