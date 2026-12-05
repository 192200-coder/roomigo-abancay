import { bootstrapApplication } from '@angular/platform-browser';
import { appConfig } from './app/app.config';
import { App } from './app/app';
import { SEASONAL_THEME, readChristmasPaused } from './app/seasonal-theme';

document.body.classList.toggle('theme-christmas', SEASONAL_THEME.christmas);
document.body.classList.toggle('christmas-motion-paused', SEASONAL_THEME.christmas && readChristmasPaused());

bootstrapApplication(App, appConfig)
  .catch((err) => console.error(err));
