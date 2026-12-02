# Ficha de trabajo: campaña SEM para RoomiGo Abancay

**Comercio Electrónico y Marketing Digital · UNAMBA · Semestre 2026-II**
Adaptación de la ficha «Campaña SEM para NovaShop» al proyecto del curso: **RoomiGo**
(<https://roomigo-abancay-4u1s.vercel.app>), plataforma de alquiler de cuartos, minidepartamentos y departamentos en Abancay.

| Integrantes | Fecha |
|---|---|
| | 01/12/2026 |

> **Simulación.** No se activó ninguna campaña ni se hizo ningún pago. Los precios, zonas y tipos de inmueble salen del
> catálogo publicado el 01/12/2026 (30 publicaciones, API pública `GET /api/v1/rooms`). El anuncio no menciona
> promociones ni disponibilidades que el sitio no tenga.

---

## Adaptación de NovaShop a RoomiGo

| Ficha original (NovaShop) | Adaptación (RoomiGo) | Fuente en el proyecto |
|---|---|---|
| Vende audífonos y teclados en Abancay | Alquila cuartos, minidepartamentos y departamentos en Abancay y Tamburco | Catálogo publicado |
| Grupo A: audífonos | **Grupo A: cuartos en alquiler** (14 publicaciones, 16 plazas, renta de S/180 a S/420) | `roomType = ROOM` |
| Grupo B: teclados | **Grupo B: departamentos y minidepartamentos en alquiler** (10 publicaciones, renta de S/580 a S/1400) | `APARTMENT`, `MINI_APARTMENT` |
| Conversión = compra confirmada | **Conversión = reserva con el pago inicial acreditado** por Mercado Pago | `docs/flujos.md`, secciones 1 y 2 |
| Ingreso por compra | **Pago inicial = primer mes + depósito** de la publicación reservada | `BookingServiceImpl` |
| Presupuesto S/300 por 7 días; CPA ≤ S/15; ROAS ≥ 3 | Se conservan las mismas metas | Ficha del docente |

Quedan fuera de la campaña las 2 casas en alquiler y las 4 publicaciones en venta: la venta se coordina con el
propietario y no pasa por la reserva, así que no puede generar la conversión elegida.

---

## Actividad 1. Diseño de la campaña

| Elemento | Respuesta del equipo |
|---|---|
| **Objetivo de conversión** | Reserva con pago inicial acreditado (pago `COMPLETED`). El valor de la conversión es el pago inicial (primer mes + depósito) en PEN. Se usa como conversión secundaria, solo para observar, el pedido de visita o solicitud de reserva (evento `generate_lead` de GA4). |
| **Público y ubicación** | Campaña solo de **Red de Búsqueda**, en español, en la provincia de Abancay (incluye Tamburco), con la opción «presencia o interés». Así también llega a quien busca desde otra provincia antes de mudarse, como un estudiante que entra a la UNAMBA o a la UTEA. Todos los dispositivos, con prioridad para el móvil. **Grupo A:** estudiantes y trabajadores que viven solos. **Grupo B:** parejas, familias y profesionales (por ejemplo, del hospital o de la DREA). |
| **Presupuesto por grupo (total S/300)** | **A: S/180** (60 %, S/25,71 por día). **B: S/120** (40 %, S/17,14 por día). A recibe más porque tiene más oferta (14 publicaciones y 16 plazas, contra 10) y más búsquedas al empezar el semestre. |
| **Grupo A: tres palabras y concordancias** | `[cuartos en alquiler abancay]` (exacta) · `"cuarto para estudiantes abancay"` (frase) · `alquiler cuarto abancay` (amplia, solo con puja inteligente por conversiones). Negativa propia del grupo: `departamento`, para no competir con B. |
| **Grupo B: tres palabras y concordancias** | `[departamentos en alquiler abancay]` (exacta) · `"minidepartamento abancay"` (frase) · `alquiler departamento abancay` (amplia, solo con puja inteligente). Negativa propia del grupo: `cuarto`, para no competir con A. |
| **Tres negativas justificadas** (de campaña) | 1. **`venta`**: la campaña es de alquiler; quien quiere comprar no puede hacer una reserva, así que gastaría clics sin conversión posible. 2. **`hotel`**: quien busca alojamiento por noches no encaja, porque RoomiGo alquila de 1 a 12 meses. 3. **`terreno`**: RoomiGo solo publica cuartos, minidepartamentos, departamentos y casas; no hay terrenos. |
| **Anuncio A: titular, descripción, CTA y destino** | **Titulares:** «Cuartos en Abancay desde S/180» · «Cuartos cerca a UNAMBA y UTEA» · «Reserva de 1 a 12 meses». **Descripción:** «Cuartos con fotos reales de fachada, cuarto y baño. Revisa el precio y reserva en línea.» **CTA:** Ver cuartos. **Destino:** `https://roomigo-abancay-4u1s.vercel.app/buscar?utm_source=google&utm_medium=cpc&utm_campaign=sem_alquiler_abancay&utm_content=cuartos` |
| **Anuncio B: titular, descripción, CTA y destino** | **Titulares:** «Departamentos en Abancay» · «Minidepartamentos desde S/580» · «Agenda una visita al inmueble». **Descripción:** «Departamentos y minidepartamentos en alquiler en Centro, Bellavista, Illanya y más zonas.» **CTA:** Ver departamentos. **Destino:** `https://roomigo-abancay-4u1s.vercel.app/buscar?utm_source=google&utm_medium=cpc&utm_campaign=sem_alquiler_abancay&utm_content=departamentos` |

**Verificación de la actividad 1.** Cada grupo tiene su tema (A: cuartos; B: departamentos y minidepartamentos), y
las negativas cruzadas evitan que los dos grupos pujen por la misma búsqueda. Cada afirmación de los anuncios está en
el sitio:

- «desde S/180»: cuarto #23. «desde S/580»: minidepartamento #8.
- Cuartos cerca de la UNAMBA (#22, #23 y #24) y de la UTEA (#1).
- Reserva de 1 a 12 meses y pedido de visita: funciones del sitio.
- Fotos obligatorias de fachada, habitación y baño: requisito para publicar.
- Zonas de B: Centro (#12 y #13), Bellavista (#4 y #5) e Illanya (#18).

Los titulares tienen como máximo 30 caracteres y las descripciones 88 y 89 (el límite de Google Ads es 90). Antes de
publicar los anuncios hay que confirmar los precios, porque el catálogo cambia.

---

## Actividad 2. Cálculo de los KPI

### Datos simulados (7 días)

Se conservan las impresiones, los clics y el gasto de la ficha. Las conversiones y los ingresos se ajustaron a RoomiGo:

- **Reservas:** el grupo A no puede tener 18 reservas, porque solo hay 16 plazas en cuartos; se usan 12. El grupo B
  conserva 4 (hay 10 publicaciones).
- **Ingreso por reserva:** es el pago inicial promedio del catálogo, redondeado a la decena.
  - A: el promedio real es S/481,43, así que el ticket es **S/480**.
  - B: el promedio real es S/1571,00, así que el ticket es **S/1570**.

| Grupo | Impresiones | Clics | Gasto | Reservas pagadas | Ingresos (pago inicial) |
|---|---:|---:|---:|---:|---:|
| A: cuartos | 6 000 | 360 | S/180 | 12 | S/5 760 (12 × S/480) |
| B: departamentos y minidepartamentos | 4 000 | 160 | S/120 | 4 | S/6 280 (4 × S/1570) |
| **Total** | **10 000** | **520** | **S/300** | **16** | **S/12 040** |

### Resultados

| KPI | Fórmula | A | B | Total |
|---|---|---:|---:|---:|
| **CTR** | Clics / impresiones × 100 | 6,00 % | 4,00 % | 5,20 % |
| **CPC** | Gasto / clics | S/0,50 | S/0,75 | S/0,58 |
| **CVR** | Reservas / clics × 100 | 3,33 % | 2,50 % | 3,08 % |
| **CPA** | Gasto / reservas | S/15,00 | S/30,00 | S/18,75 |
| **ROAS** | Ingresos / gasto | 32,00 | 52,33 | 40,13 |

### Procedimiento

- **CTR:** A = 360 / 6000 × 100 = **6,00 %**; B = 160 / 4000 × 100 = **4,00 %**; total = 520 / 10 000 × 100 = **5,20 %**.
- **CPC:** A = 180 / 360 = **S/0,50**; B = 120 / 160 = **S/0,75**; total = 300 / 520 = 0,5769 ≈ **S/0,58**.
- **CVR:** A = 12 / 360 × 100 = 3,333 ≈ **3,33 %**; B = 4 / 160 × 100 = **2,50 %**; total = 16 / 520 × 100 = 3,077 ≈ **3,08 %**.
- **CPA:** A = 180 / 12 = **S/15,00**; B = 120 / 4 = **S/30,00**; total = 300 / 16 = **S/18,75**.
- **ROAS:** A = 5760 / 180 = **32,00**; B = 6280 / 120 = 52,333 ≈ **52,33**; total = 12 040 / 300 = 40,133 ≈ **40,13**.

Los totales se calcularon con las sumas de los datos brutos, no con el promedio de A y B.

---

## Actividad 3. Optimización

**1. ¿Qué grupo cumple ambas metas?**
**El grupo A.** Su CPA es S/15,00, justo en el máximo permitido de S/15, y su ROAS de 32,00 supera el mínimo de 3. El
grupo B cumple el ROAS (52,33) pero no el CPA: S/30,00 es el doble del máximo.

**2. ¿Qué hipótesis explica el rendimiento del grupo B? ¿Qué dato adicional revisaríamos?**
Un departamento es una decisión de más dinero: el pago inicial promedio es S/1571, contra S/481 de un cuarto. Por eso
el visitante suele pedir una visita antes de reservar, y la reserva pagada puede caer fuera de los 7 días medidos.
Además, el CTR de B (4 %) es menor que el de A (6 %), y el anuncio lleva a `/buscar`, donde también aparecen cuartos.
Revisaríamos tres datos:

- el informe de términos de búsqueda;
- los pedidos de visita de B (`generate_lead` con `lead_source = visita`) y cuántos terminan en una reserva;
- los días que pasan entre el clic y el pago.

También conviene notar que una meta de CPA igual para los dos grupos no tiene en cuenta que el ticket de B es 3,3
veces mayor: con menos gasto, B produce más ingresos que A.

**3. Cambio propuesto y KPI a evaluar en 7 días más**
**Cambio:** llevar el anuncio B a un destino que muestre solo departamentos y minidepartamentos, y añadir el pedido de
visita como conversión secundaria. Hoy `/buscar` no recibe el tipo por la dirección; habría que agregar un parámetro
como `?tipo=departamento`.
**KPI:** el **CVR del grupo B**. Con un CPC de S/0,75, el CPA solo baja a S/15 si el CVR llega a 0,75 / 15 = **5 %**,
el doble del actual (2,50 %).

**4. Resultado después del gasto, con margen de contribución del 30 % (dato de la ficha)**

| Grupo | Margen (30 % de los ingresos) | − Gasto | Resultado |
|---|---:|---:|---:|
| A | 0,30 × 5760 = S/1728 | S/180 | **S/1548** |
| B | 0,30 × 6280 = S/1884 | S/120 | **S/1764** |
| Total | S/3612 | S/300 | **S/3312** |

**¿Un ROAS mayor que 1 garantiza rentabilidad? No.** El ROAS compara ingresos con gasto, pero la ganancia depende del
margen. Con un margen del 30 %, la campaña solo cubre su costo si el ROAS llega a **1 / 0,30 = 3,33**. Por eso la meta
de la ficha (ROAS ≥ 3) se queda corta: con un ROAS de 3 y S/300 de gasto, los ingresos son S/900, el margen S/270 y el
resultado **−S/30**.

**En RoomiGo la diferencia es aún mayor.** El pago inicial le corresponde al propietario, y el sistema no le aplica
ninguna comisión. El único ingreso propio de RoomiGo es la tarifa de publicación de S/15, que pagan los propietarios.
Una campaña dirigida a inquilinos puede mostrar un ROAS de 40,13 sobre el valor de las reservas y, aun así, dejarle a
RoomiGo un resultado directo de **−S/300**. Su beneficio es indirecto: más demanda atrae a más propietarios que pagan
por publicar.

### Propuesta de optimización

Mantener el grupo A con su presupuesto, porque cumple las dos metas. En el grupo B, cambiar el destino por un catálogo
que muestre solo departamentos y minidepartamentos, y medir el pedido de visita como conversión secundaria. Fijar un
CPA objetivo para cada grupo según su ticket, en lugar de S/15 para los dos. Revisar cada semana los términos de
búsqueda y agregar las negativas que aparezcan. Evaluar el CVR de B en los siguientes 7 días, con una meta del 5 %.
Para decidir si la campaña conviene a RoomiGo, medir la rentabilidad con su propio ingreso (tarifas de publicación),
no con el valor de las reservas.

---

## Medición en el sitio (preparación técnica)

| Necesidad de la campaña | Estado en RoomiGo |
|---|---|
| Separar el tráfico de cada anuncio | URLs de destino con `utm_source=google`, `utm_medium=cpc`, `utm_campaign=sem_alquiler_abancay` y `utm_content=cuartos` o `departamentos`. |
| Que GA4 reciba los UTM y el `gclid` | **Corregido en la rama `feat/sem-medicion-campanas` (commit `0290b99`).** Antes, la app enviaba la página vista sin la consulta, y la visita llegaba como tráfico directo. Comprobado en el navegador con Edge, también cuando el visitante acepta el aviso de cookies después de entrar. |
| Consentimiento | GA4 solo mide si el visitante acepta el aviso. Quien lo rechaza no aparece en los informes, así que GA4 contará menos clics de los que reporta Google Ads. |
| Pedido de visita o de reserva | Evento `generate_lead`, ya implementado. |
| Reserva pagada (conversión principal) | **Pendiente.** Hoy se registra `begin_checkout` al ir a pagar, pero no hay un evento `purchase` cuando Mercado Pago confirma el pago. Habría que agregarlo antes de usar esta conversión en Google Ads. |

---

## Ticket de salida individual

**Diferencia entre SEO y SEM.** El SEO consigue visitas **orgánicas**: se optimiza el sitio (contenido, velocidad,
sitemap, indexación en Search Console) para aparecer en los resultados gratuitos. Tarda semanas, pero no se paga por
clic. El SEM consigue visitas **pagadas**: se compran anuncios en el buscador por palabra clave y se paga por cada
clic (CPC). Da resultados de inmediato, pero el tráfico se corta cuando se acaba el presupuesto. En RoomiGo, el
trabajo con PageSpeed y Search Console fue SEO; esta campaña de Google Ads es SEM.

**Fórmula del CTR.** CTR = clics / impresiones × 100.

**¿Por qué el ROAS no es sinónimo de utilidad?** El ROAS solo divide los ingresos entre el gasto en anuncios. No
descuenta el costo de lo vendido ni los demás gastos, y tampoco distingue de quién es el dinero. En RoomiGo, el pago
inicial de una reserva es del propietario, así que un ROAS alto no significa ganancia para la plataforma. La utilidad
se calcula como margen − gasto publicitario.
