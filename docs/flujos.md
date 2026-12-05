# Flujos de negocio

## 1. Reserva por meses

![Secuencia de reserva](informe/diagramas/secuencia-reserva.png)

1. El inquilino elige la **fecha de inicio** y la **duración (1 a 12 meses)**. La fecha de fin se calcula:
   `endDate = startDate + months` (si el día no existe en el mes destino se usa el último, p. ej. 31-ene + 1 = 28-feb).
2. El backend valida que el cuarto esté disponible y que no haya otra reserva pendiente o confirmada que se solape.
3. Se guardan dos montos:
   - **Total del contrato** = renta mensual × meses + depósito.
   - **Pago inicial** = primer mes + depósito (lo que se cobra por Mercado Pago).
4. El propietario recibe una notificación y **aprueba o rechaza**. Aprobar no alquila el cuarto todavía:
   el cuarto pasa a *Alquilado* cuando se acredita el pago.

Estados de la reserva (el backend rechaza con 409 cualquier otro cambio):

| Desde | Puede pasar a | Condición |
|---|---|---|
| `PENDING` | `CONFIRMED`, `REJECTED`, `CANCELLED` | — |
| `CONFIRMED` | `CANCELLED` | sin pago acreditado (si está pagada, primero se reembolsa en Mercado Pago) |
| `CONFIRMED` | `COMPLETED` | con pago acreditado |
| `REJECTED`, `CANCELLED`, `COMPLETED` | — | son finales |

Repetir el mismo estado (doble clic) no es un error ni vuelve a notificar.

## 2. Pago con Mercado Pago (Checkout Pro)

![Secuencia de pago](informe/diagramas/secuencia-pago.png)

1. Con la reserva aprobada, el inquilino pulsa **Pagar**. El backend comprueba que sea el inquilino de esa reserva y
   que esté `CONFIRMED`, crea o reutiliza el registro de pago (`PENDING`) y pide a Mercado Pago una **preferencia**.
   La preferencia **vence a las 24 h** (también los códigos de PagoEfectivo/PayCash), lleva la categoría `services`
   y el nombre del comprador; su correo solo se envía con una cuenta real (con una de prueba, mezclar un correo
   real hace fallar el checkout).
2. El usuario paga en la página de Mercado Pago (Yape, tarjetas o PagoEfectivo). RoomiGo no ve datos de tarjeta.
3. Mercado Pago lo devuelve a `/?pago=resultado&payment_id=…`. El frontend llama a
   `GET /payments/mercadopago/confirm` y el backend **consulta el pago a la API de Mercado Pago**.
4. `PaymentReconciler` aplica el resultado:
   - bloquea el registro (el webhook puede llegar a la vez),
   - exige que monto y moneda coincidan (si no, `FAILED` con detalle `monto_no_coincide`),
   - exige que la reserva siga `CONFIRMED`: si el propietario la canceló mientras el inquilino pagaba, el cuarto no
     cambia y el pago queda `FAILED` con detalle `reserva_no_vigente`,
   - un segundo cobro aprobado de algo ya pagado no cambia el pago: queda como `cobro_duplicado` para devolverlo,
   - es idempotente y un pago `COMPLETED` no retrocede por un intento rechazado que llega tarde.
5. Si quedó `COMPLETED`: el cuarto pasa a `RENTED`, se publica `PaymentCompletedEvent` y se notifica a ambas partes.
6. El **webhook** es la vía de respaldo (PagoEfectivo se acredita después, o el usuario cierra la pestaña):
   valida la firma `x-signature` y usa la misma conciliación. Si Mercado Pago no responde, devuelve 502 para que
   reintente.

7. Si el comprador vuelve **sin sesión** (venció o entró por otro dominio), el frontend guarda el `payment_id` en
   `sessionStorage`, abre el acceso y lo confirma en cuanto inicia sesión.

**Cobros por reembolsar.** `monto_no_coincide`, `reserva_no_vigente` y `cobro_duplicado` son cobros que Mercado
Pago hizo pero RoomiGo no aplicó. Cada uno se guarda aparte en la tabla `payment_refunds` (V11), así que dos cobros
de la misma reserva no se tapan entre sí. Aparecen en *Admin → Pasarela de pagos* con su número de operación y el
monto realmente cobrado hasta que se devuelven desde la cuenta de Mercado Pago; el webhook del reembolso los marca
como devueltos. Devolver un cobro que no es el aplicado (p. ej. el duplicado) no deshace el pago bueno.

**Pasarela de pagos (admin).** `GET /api/v1/admin/payments/gateway` informa la cuenta que cobra (prueba o real),
los medios activos, la URL de vuelta, el webhook y su firma, los totales y los cobros por reembolsar. Nunca devuelve
credenciales; la cuenta y los medios se guardan 10 min en memoria. Reemplaza a la antigua sección de QR de
Yape/Plin, que guardaba las imágenes solo en el navegador del administrador.

Mapeo de estados: `approved` → COMPLETED · `pending`/`in_process`/`authorized` → PENDING ·
`rejected`/`cancelled` → FAILED · `refunded`/`charged_back` → REFUNDED.

## 3. Publicación y moderación de un cuarto

1. El propietario registra su inmueble (propiedad) y publica cuartos con precio, depósito, tipo, servicios y fotos.
2. La publicación queda **`PENDING_APPROVAL`**. El propietario paga la **tarifa de publicación** (S/ 15 por
   defecto) desde *Mis inmuebles* con el mismo flujo de Mercado Pago.
3. El administrador la **aprueba** (`AVAILABLE`, visible en el catálogo) o la **rechaza** con un motivo (`REJECTED`).
   El propietario recibe una notificación en ambos casos. **Solo se aprueba con la tarifa pagada** (decisión del
   5/12/2026): sin pago, el botón «Aprobar» está desactivado y el backend responde 409.

Los estados de moderación (`PENDING_APPROVAL`, `REJECTED`) solo los asigna el administrador, y sacar una publicación
de ellos exige la tarifa pagada, sea con «Aprobar», con `PATCH /rooms/{id}/status` o al editar el anuncio. El
propietario no puede publicarse solo (403).

## 4. Notificaciones

| Evento | Destinatario | Tipo |
|---|---|---|
| Nueva solicitud de reserva | Propietario | `BOOKING_REQUEST` |
| Reserva aprobada (incluye el monto a pagar) | Inquilino | `BOOKING_APPROVED` |
| Reserva rechazada | Inquilino | `BOOKING_REJECTED` |
| Reserva cancelada | Propietario | `BOOKING_CANCELLED` |
| Pago inicial acreditado | Inquilino y propietario | `PAYMENT_CONFIRMED` / `PAYMENT_RECEIVED` |
| Tarifa de publicación pagada | Propietario | `PUBLICATION_PAID` |
| Cuarto aprobado o rechazado | Propietario | `ROOM_APPROVED` / `ROOM_REJECTED` |
| Nueva reseña | Propietario | `REVIEW_RECEIVED` |

La campana del navbar consulta el contador cada 45 s solo con la pestaña visible y **sin mostrar errores**: un
fallo de red se reintenta en el siguiente ciclo. Al hacer clic en un aviso se marca como leído y se abre la sección
correspondiente.
