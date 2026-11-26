/**
 * Funciones que dependen de configuración externa.
 *
 * Acceso con Google: el backend lo tiene desactivado (AuthServiceImpl.isSocialAuthSecurelyConfigured) hasta
 * configurar OAuth y SMTP. Para activarlo: habilitarlo en el backend, volver a cargar
 * https://accounts.google.com/gsi/client en index.html y agregar accounts.google.com a la CSP de vercel.json.
 */
export const SOCIAL_LOGIN_ENABLED = false;
