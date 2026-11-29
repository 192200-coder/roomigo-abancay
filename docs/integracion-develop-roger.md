# Integración de la rama `develop-Roger` (28 de noviembre de 2026)

La rama `develop-Roger` (13 commits, hasta `9d770b8`) se fusionó en `feat/integrar-develop-roger`. No entró
completa: se trajo lo que funciona con el backend y el Supabase que están publicados, y se dejó fuera lo que los
habría roto. Esta nota explica qué pasó con cada parte, para seguir trabajando sobre la misma base.

## Lo que entró

| Cambio | Dónde |
|---|---|
| Sección **Usuarios** en el panel de administración (lista, búsqueda y filtro por rol) | `GET /api/v1/admin/users`, `admin-users.component.*`, `/admin/usuarios` |
| **Menú de perfil** en el navbar (Mi perfil, Configuraciones, Cerrar sesión) | `navbar.component.*` |
| **Modal de acceso** renovado: etiquetas sin íconos, marca de rol elegido y **errores bajo cada campo** del registro | `auth-modal.*`, `auth-register.*`, `app.ts` |
| Los modales **ya no se cierran** al hacer clic fuera (no se pierde lo escrito) | plantillas de `ui/modals` |
| **Avisos (toasts)** más sobrios y con tokens de modo oscuro | `app.css` |
| Sin aviso de error cuando no hay pedidos de visita | `app.ts` |
| **Sin `mock-data.ts`**: el frontend ya no inventa datos cuando falla la API | `roomix-api.service.ts` |
| **Interceptor HTTP** que adjunta el token | `core/auth.interceptor.ts` |
| Pruebas del frontend con **Vitest** | `angular.json`, `*.spec.ts` |
| Largo máximo de título (120) y descripción (2000) de publicaciones; sin acceso a `/h2-console`; `.gitignore` de llaves y certificados | backend |

Ajustes hechos al integrarlo:

- El interceptor solo cierra la sesión ante un 401 **si el token venció**. El backend también responde 401 a
  «no tienes permiso sobre esta reserva/publicación», y en ese caso no hay que sacar a la persona de su cuenta.
- El formulario de registro se rehízo sobre el de `main`: el de la rama tenía las tildes dañadas (`Ã³` en vez de
  `ó`) al guardarse con otra codificación. Los archivos deben guardarse en **UTF-8**.
- Se corrigieron las tildes de los mensajes de `RoomRequestDto`.

## Lo que no entró, y por qué

| Cambio | Motivo |
|---|---|
| `app.jwt.secret` fijo en `application.properties` | **Riesgo de seguridad.** El repositorio es público: con esa clave cualquiera puede firmar un token de administrador. El secreto va solo en la variable `APP_JWT_SECRET`. |
| Verificación de correo obligatoria (OTP) y migración `V10__verificacion_correo.sql` | En Render no hay SMTP configurado: el registro respondería 503 y nadie podría crear cuenta. Además su `V10` choca con la `V10__proteger_tablas_en_supabase.sql` ya aplicada en producción (el backend no arrancaría). |
| Acceso con Google mediante **Supabase Auth** (`supabase.client.ts`, `/auth/supabase`, `profiles.sql`) | Apunta a otro proyecto de Supabase (`abqlgdkulypnliyvregg`), no al de producción. El acceso con Google del backend publicado ya funciona con Google Identity Services. |
| Solo correos `@gmail.com`, `@hotmail.com` y `@outlook.com` | Bloquearía correos institucionales (`@unamba.edu.pe`) y las cuentas demo `@roomix.test`. |
| Teléfono obligatorio | Es opcional por decisión del equipo; si se da, se valida (9 dígitos). |
| Límite de 5 intentos de login por minuto | Demasiado estricto para la presentación y para cargar los datos demo; se mantiene el límite actual (20). |
| Borrado de `scripts/datos-demo.mjs` y de las fotos de `frontend/public/images/demo/` | Son los datos de demostración que usa el sitio publicado. |
| `frontend/vercel.json` y `api/render.yaml` de la rama | Apuntan a otro backend; los de producción están en `frontend/vercel.json` y `render.yaml` (raíz). |
| Cambios de puertos (`5433`) y Mailpit en `docker-compose.yml` / `iniciar.ps1` | Configuración local de un solo equipo. |

## Para seguir trabajando

1. **Cambiar el secreto JWT** de cualquier backend que haya usado la clave fija de la rama: ya es pública.
2. Crear las ramas nuevas desde `main` actualizado (`git switch main && git pull && git switch -c mi-rama`).
3. Migraciones nuevas: la siguiente es **`V11__…`**; nunca reutilizar un número ya aplicado.
4. Si se quiere la verificación por correo: configurar SMTP en Render primero, hacerla **opcional** (que el
   registro funcione sin SMTP) y subirla como `V11`.
