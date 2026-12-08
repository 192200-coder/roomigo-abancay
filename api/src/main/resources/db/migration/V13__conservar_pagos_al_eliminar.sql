-- V13: al eliminar una publicación se conservan sus pagos (decisión del usuario del 7/12/2026).
--
-- Antes, borrar una publicación con su tarifa pagada fallaba por la clave foránea payments.room_id, y una con
-- reservas pagadas, por payments.reservation_id. Ahora el pago queda en el historial de cobros sin enlace:
-- 1) Las dos claves foráneas pasan a ON DELETE SET NULL.
-- 2) payments_target_check admite el pago huérfano (sin cuarto ni reserva), siempre que no apunte al destino
--    equivocado.
-- 3) payments.target_title guarda el título de la publicación al borrarla, para que el administrador sepa qué se
--    cobró (external_reference conserva el id: PUBLICATION-31, BOOKING-12).
-- 4) payment_refunds admite el motivo publicacion_eliminada: Mercado Pago cobró una publicación que ya no existe
--    (el propietario la borró con el pago en curso).

ALTER TABLE public.payments DROP CONSTRAINT fk_payments_room;
ALTER TABLE public.payments
    ADD CONSTRAINT fk_payments_room FOREIGN KEY (room_id) REFERENCES public.rooms (id) ON DELETE SET NULL;

ALTER TABLE public.payments DROP CONSTRAINT fkp8yh4sjt3u0g6aru1oxfh3o14;
ALTER TABLE public.payments
    ADD CONSTRAINT fk_payments_reservation FOREIGN KEY (reservation_id) REFERENCES public.reservations (id) ON DELETE SET NULL;

ALTER TABLE public.payments DROP CONSTRAINT payments_target_check;
ALTER TABLE public.payments ADD CONSTRAINT payments_target_check CHECK (
    (purpose = 'BOOKING' AND room_id IS NULL) OR
    (purpose = 'ROOM_PUBLICATION' AND reservation_id IS NULL)
);

ALTER TABLE public.payments ADD COLUMN target_title varchar(150);

ALTER TABLE public.payment_refunds DROP CONSTRAINT payment_refunds_reason_check;
ALTER TABLE public.payment_refunds ADD CONSTRAINT payment_refunds_reason_check
    CHECK (reason IN ('monto_no_coincide', 'reserva_no_vigente', 'cobro_duplicado', 'publicacion_sin_costo',
                      'publicacion_eliminada'));
