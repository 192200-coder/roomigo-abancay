# Documentación de RoomiGo (Roomix Abancay)

| Documento | Contenido |
|---|---|
| [Arquitectura](arquitectura.md) | Stack con versiones, capas del backend, frontend, seguridad y despliegue |
| [Modelo de datos](modelo-datos.md) | Diagrama ER, migraciones Flyway, tablas, columnas y enums |
| [API REST](api.md) | Los 41 endpoints con método, ruta, rol requerido y descripción |
| [Flujos de negocio](flujos.md) | Reserva por meses, pago con Mercado Pago, moderación y notificaciones |
| [Pruebas](pruebas.md) | Pruebas automatizadas, validaciones en navegador e integración con Mercado Pago |
| [Hoja de ruta](hoja-de-ruta.md) | Qué está hecho y qué sigue: Fase 5 (casas y venta), fotos obligatorias, seguridad y despliegue |
| [Instalación](../README.md) | Cómo levantar el proyecto en local |
| [Auditoría de seguridad](auditoria-seguridad.md) | Hallazgos de seguridad y calidad, con su estado actual |
| [Esquema heredado de Supabase](esquema-heredado-supabase.md) | Tablas del esquema original, antes de Flyway |
| [Reglas para contribuir](../CONTRIBUTING.md) | Flujo con ramas y pull requests, qué no se debe romper en producción y por qué |
| [Pendientes manuales](pendientes-manuales.md) | Acciones en paneles externos (Render, Vercel, Google, Mercado Pago) y siguiente sesión |
| [Despliegue: Render](despliegue-render.md) · [Vercel](despliegue-vercel.md) | Cómo está publicado el backend y el frontend |
| [Google: Analytics y Search Console](analitica-google.md) · [Auditoría PageSpeed](auditoria/) | Medición, indexación y resultados antes/después |
| [Plan de rendimiento en celulares](plan-rendimiento-movil.md) | Diagnóstico de PageSpeed móvil del 4/12 y plan en 3 fases para llegar a 90+ |
| [Aviso para el equipo (5/12)](aviso-companero-5dic.md) | **Leer al hacer pull:** qué cambió del 3 al 5/12 (PR #6–#33), cómo ponerse al día y qué cuidar al programar |
| [Integración de develop-Roger](integracion-develop-roger.md) | Qué entró de la rama del compañero (28/11 y 30/11), revisión del tema navideño (4/12) y cómo seguir |
| [Entregables (Word / PDF)](entregables/) | **Informe de documentación técnica** (con anexos: informe del proyecto e instalación) y **Manual de usuario** |

Material para el informe y el manual de usuario: [`informe/`](informe/) (capturas por rol y diagramas).

> Las tablas de `api.md` y `modelo-datos.md` se generaron a partir del código y de la base migrada; si cambia el
> esquema o un controlador, conviene regenerarlas.
