import { describe, expect, it } from 'vitest';
import { escaparHtml } from './escapar-html';

describe('escaparHtml', () => {
  it('neutraliza etiquetas y atributos de un título malicioso', () => {
    const titulo = '<img src=x onerror="alert(1)"> & \'cuarto\'';
    expect(escaparHtml(titulo)).toBe('&lt;img src=x onerror=&quot;alert(1)&quot;&gt; &amp; &#39;cuarto&#39;');
  });

  it('no deja etiquetas vivas al insertarlo en el DOM', () => {
    const div = document.createElement('div');
    div.innerHTML = `<td>${escaparHtml('<script>alert(1)</script><b>x</b>')}</td>`;
    expect(div.querySelector('script, b, img')).toBeNull();
    expect(div.textContent).toBe('<script>alert(1)</script><b>x</b>');
  });

  it('acepta números, null y undefined', () => {
    expect(escaparHtml(42)).toBe('42');
    expect(escaparHtml(null)).toBe('');
    expect(escaparHtml(undefined)).toBe('');
  });
});
