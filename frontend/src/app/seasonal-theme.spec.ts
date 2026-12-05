import { afterEach, describe, expect, it } from 'vitest';
import { isChristmasSeason, readChristmasPaused, saveChristmasPaused } from './seasonal-theme';

describe('isChristmasSeason', () => {
  it('se activa todo diciembre', () => {
    expect(isChristmasSeason(new Date(2026, 11, 1))).toBe(true);
    expect(isChristmasSeason(new Date(2026, 11, 31, 23, 59))).toBe(true);
  });

  it('sigue hasta la Bajada de Reyes (6 de enero) y se apaga después', () => {
    expect(isChristmasSeason(new Date(2027, 0, 6, 23, 59))).toBe(true);
    expect(isChristmasSeason(new Date(2027, 0, 7))).toBe(false);
  });

  it('no se activa el resto del año', () => {
    expect(isChristmasSeason(new Date(2026, 10, 30))).toBe(false);
    expect(isChristmasSeason(new Date(2027, 6, 15))).toBe(false);
  });
});

describe('pausa de las animaciones navideñas', () => {
  afterEach(() => saveChristmasPaused(false));

  it('recuerda la pausa entre páginas y visitas', () => {
    expect(readChristmasPaused()).toBe(false);
    saveChristmasPaused(true);
    expect(readChristmasPaused()).toBe(true);
    saveChristmasPaused(false);
    expect(readChristmasPaused()).toBe(false);
  });
});
