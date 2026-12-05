import { DOCUMENT } from '@angular/common';
import { mergeApplicationConfig, ApplicationConfig, inject, provideAppInitializer } from '@angular/core';
import { provideServerRendering, withRoutes } from '@angular/ssr';
import { appConfig } from './app.config';
import { serverRoutes } from './app.routes.server';
import { SEASONAL_THEME } from './seasonal-theme';

const serverConfig: ApplicationConfig = {
  providers: [
    provideServerRendering(withRoutes(serverRoutes)),
    // En el navegador lo pone main.ts antes de arrancar. Al prerenderizar también hace falta: sin la clase, los
    // adornos navideños (christmas-theme.css) se pintan en flujo normal y empujan la página hasta que hidrata.
    provideAppInitializer(() => {
      inject(DOCUMENT).body.classList.toggle('theme-christmas', SEASONAL_THEME.christmas);
    }),
  ],
};

export const config = mergeApplicationConfig(appConfig, serverConfig);
