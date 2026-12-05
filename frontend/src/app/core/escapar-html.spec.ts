import { describe, expect, it } from 'vitest';
import { escaparCeldaExcel, escaparHtml } from './escapar-html';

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

describe('escaparCeldaExcel', () => {
  it('evita que Excel tome el texto como fórmula', () => {
    expect(escaparCeldaExcel('=HYPERLINK("http://x","clic")')).toBe('&#39;=HYPERLINK(&quot;http://x&quot;,&quot;clic&quot;)');
    expect(escaparCeldaExcel('+51 999')).toBe('&#39;+51 999');
    expect(escaparCeldaExcel('@SUM(A1)')).toBe('&#39;@SUM(A1)');
  });

  it('deja igual el texto normal', () => {
    expect(escaparCeldaExcel('Cuarto en Tamburco')).toBe('Cuarto en Tamburco');
    expect(escaparCeldaExcel('S/. 450.00')).toBe('S/. 450.00');
  });
});
