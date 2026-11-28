# Despliegue del backend en Render (con Supabase propio)

Guía para publicar la API de RoomiGo desde este repositorio (`192200-coder/roomigo-abancay`, rama `main`).
El frontend se publica después, cuando haya dominio (Vercel o sitio estático); mientras tanto se puede probar
la API publicada con el frontend local.

Todo lo de Render está en [`render.yaml`](../render.yaml) (Blueprint). Tiempo estimado: 30–40 minutos.

## Resumen

| Pieza | Dónde | Plan |
|---|---|---|
| Base de datos PostgreSQL | Supabase, proyecto propio, región **East US (North Virginia)** | Gratis |
| API Spring Boot (Docker) | Render, servicio `roomigo-api`, región **Virginia** | Gratis |
| Frontend | Pendiente | — |

Ten a mano: una contraseña nueva para la base, el correo y la contraseña del administrador de producción y,
si quieres pagos, las credenciales de Mercado Pago de `api/.env`.

## 1. Crear la base en Supabase

1. Entra a <https://supabase.com> con tu cuenta y pulsa **New project**.
2. Nombre: `roomigo`. **Database password:** genera una y guárdala (la pide Render en el paso 2).
   Región: **East US (North Virginia)**, la misma que el servicio de Render.
3. Cuando el proyecto esté listo, pulsa **Connect** (arriba) y elige **Session pooler**.
   No uses *Direct connection* (es solo IPv6 y Render no llega) ni *Transaction pooler* (puerto 6543, rompe las
   consultas preparadas de Java).
4. De la cadena que aparece, del tipo
   `postgresql://postgres.abcdefghijk:[YOUR-PASSWORD]@aws-0-us-east-1.pooler.supabase.com:5432/postgres`,
   saca tres valores:

   | Variable de Render | Valor |
   |---|---|
   | `SPRING_DATASOURCE_URL` | `jdbc:postgresql://aws-0-us-east-1.pooler.supabase.com:5432/postgres?sslmode=require` (el host que te muestre Supabase) |
   | `SPRING_DATASOURCE_USERNAME` | `postgres.abcdefghijk` (con el punto y el identificador del proyecto) |
   | `SPRING_DATASOURCE_PASSWORD` | la contraseña del punto 2 |

No hace falta crear tablas: Flyway las crea solas al primer arranque (V1 a V10). La V10 activa RLS y quita los
permisos de la API pública de Supabase, porque RoomiGo solo entra por el backend.
Opcional: en **Project Settings → Data API** puedes desactivar la API pública; RoomiGo no la usa.

## 2. Crear el servicio en Render

1. Entra a <https://dashboard.render.com> con GitHub (cuenta `192200-coder`) y autoriza el repositorio
   `roomigo-abancay`.
2. **New → Blueprint**, elige el repositorio y la rama `main`. Render lee `render.yaml` y muestra el servicio
   `roomigo-api`.
3. Completa las variables que pide (las demás ya vienen en el archivo):

   | Variable | Qué poner |
   |---|---|
   | `SPRING_DATASOURCE_URL`, `_USERNAME`, `_PASSWORD` | Los tres valores del paso 1 |
   | `APP_ADMIN_INITIAL_EMAIL` | Correo del administrador de producción |
   | `APP_ADMIN_INITIAL_PASSWORD` | Contraseña nueva: 8+ caracteres, con mayúscula, número y símbolo. No reutilices la local |
   | `APP_CORS_ALLOWED_ORIGINS` | `http://localhost:4200` (hasta que el frontend tenga dominio) |
   | `MP_ACCESS_TOKEN`, `MP_WEBHOOK_SECRET` | Los de `api/.env` (cuenta vendedora de prueba). Vacíos = pagos desactivados |
   | `MP_BACK_URL_BASE` | `http://localhost:4200` por ahora |
   | `MP_WEBHOOK_URL` | Déjalo vacío; se completa en el paso 4 cuando sepas la URL del servicio |
   | `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` | Opcional. Gmail + **contraseña de aplicación**. Vacíos = el código de recuperación solo sale en el log |

   `APP_JWT_SECRET` lo genera Render solo. `GOOGLE_CLIENT_ID` ya está en el archivo.
4. Pulsa **Apply**. El primer despliegue construye la imagen Docker (unos 5–10 minutos) y luego arranca.
   **El primer arranque en el plan gratis es lento** (0,1 CPU): en el ensayo local con los mismos límites tardó
   **unos 4 minutos** hasta responder en `/health` (usando ~245 MB de los 512 MB). Es normal; no lo canceles.
5. En **Logs** deberías ver `Successfully applied 10 migrations` y `Started ApiApplication`.

## 3. Comprobar que funciona

Copia la URL del servicio (arriba en el panel, p. ej. `https://roomigo-api.onrender.com`; si el nombre estaba
ocupado, Render le agrega un sufijo) y abre:

- `https://<tu-servicio>.onrender.com/health` → debe responder `UP`.
- `https://<tu-servicio>.onrender.com/swagger-ui.html` → la documentación de la API.

## 4. Mercado Pago (si lo activaste)

1. En Render, pon `MP_WEBHOOK_URL=https://<tu-servicio>.onrender.com/api/v1/payments/mercadopago/webhook` y guarda
   (vuelve a desplegar solo).
2. En el panel de Mercado Pago (**Tus integraciones → tu aplicación → Webhooks**), cambia la URL del webhook a esa
   misma dirección, con el tema **Pagos**. La clave secreta sigue siendo `MP_WEBHOOK_SECRET`.

## 5. Cargar los datos demo de Abancay

El script crea las cuentas demo (`@roomix.test`, contraseña `Demo12345!`), los inmuebles con fotos, reservas,
reseñas y visitas, usando la API. Desde la raíz del repo, en PowerShell:

```powershell
$env:ROOMIGO_API = "https://<tu-servicio>.onrender.com/api/v1"
$env:ROOMIGO_ADMIN_EMAIL = "<APP_ADMIN_INITIAL_EMAIL>"
$env:ROOMIGO_ADMIN_PASSWORD = "<APP_ADMIN_INITIAL_PASSWORD>"
node scripts/datos-demo.mjs
```

Tarda varios minutos: el backend limita las peticiones por minuto y el script espera solo cuando hace falta.
Se puede repetir sin duplicar datos.

## 6. Probar con el frontend local

Con `ng serve` en `http://localhost:4200`, abre la consola del navegador (F12) y escribe:

```js
localStorage.setItem('ROOMIX_API_URL', 'https://<tu-servicio>.onrender.com/api/v1'); location.reload();
```

Para volver al backend local: `localStorage.removeItem('ROOMIX_API_URL'); location.reload();`.
El acceso con Google funciona porque `http://localhost:4200` ya está autorizado en Google Cloud Console.

## Plan gratis: qué esperar

- El servicio **se duerme tras 15 minutos sin visitas**; la primera petición después lo despierta y tarda lo que
  un arranque. Antes de una presentación, abre `/health` unos minutos antes.
- 750 horas gratis al mes por cuenta (alcanza para un servicio encendido todo el mes).
- Supabase gratis **pausa el proyecto tras 7 días sin uso**; se reactiva desde su panel (**Restore**).

## Problemas frecuentes

| Síntoma en los logs | Causa y solución |
|---|---|
| `Connection attempt failed` / tiempo de espera al conectar | Usaste *Direct connection*. Copia la cadena de **Session pooler** |
| `password authentication failed` | El usuario debe ser `postgres.<id-del-proyecto>`, no solo `postgres` |
| `Found non-empty schema(s) "public" without schema history table` | La base no está vacía. Usa un proyecto nuevo de Supabase (o, solo si adoptas una base existente, `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true` tras respaldarla) |
| `APP_ADMIN_INITIAL_PASSWORD es obligatorio` | Falta la variable en Render |
| `APP_JWT_SECRET debe ser una clave Base64…` | Borra la variable y vuelve a crearla con **Generate** |
| El navegador muestra error de CORS | Falta el origen exacto del frontend en `APP_CORS_ALLOWED_ORIGINS` (separados por comas, sin `/` final) |

## Cuando el frontend tenga dominio

1. Render: `APP_CORS_ALLOWED_ORIGINS=https://<dominio-del-frontend>` y `MP_BACK_URL_BASE=https://<dominio-del-frontend>`.
2. Google Cloud Console → cliente OAuth web → **Orígenes de JavaScript autorizados**: agregar el dominio.
3. Si es Vercel: en `frontend/vercel.json`, la regla `/api/v1/:path*` debe apuntar a la URL del servicio nuevo
   (hoy apunta a `backendroomigo.onrender.com`, el del despliegue anterior).
