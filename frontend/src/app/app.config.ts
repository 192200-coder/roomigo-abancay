import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter } from '@angular/router';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { registerLocaleData } from '@angular/common';
import localeEsPE from '@angular/common/locales/es-PE';
import { routes } from './app.routes';
import { authInterceptor } from './core/auth.interceptor';
import { cdnCacheInterceptor } from './core/cdn-cache.interceptor';
import { provideClientHydration, withIncrementalHydration } from '@angular/platform-browser';

// Datos de idioma para mostrar fechas en español de Perú (pipe date con 'es-PE').
// No se cambia LOCALE_ID global para no alterar el formato numérico existente.
registerLocaleData(localeEsPE, 'es-PE');

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    provideHttpClient(withFetch(), withInterceptors([authInterceptor, cdnCacheInterceptor])),
    // Incremental: los bloques @defer (hydrate on ...) del inicio se activan al verse. Incluye event replay, que agrega
    // scripts en línea al HTML prerenderizado: sus hashes van en la CSP (verificar-prerender.mjs lo comprueba).
    provideClientHydration(withIncrementalHydration()),
  ],
};
