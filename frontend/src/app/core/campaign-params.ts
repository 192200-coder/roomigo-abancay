/**
 * Parámetros de campaña de la URL de llegada (anuncios de Google Ads, enlaces con UTM).
 *
 * GA4 atribuye la visita a una campaña leyendo estos parámetros en `page_location`. La app envía las
 * páginas vistas a mano y sin la consulta, así que sin esto un clic en un anuncio aparecería como
 * tráfico directo. Solo se conservan los parámetros de atribución, nunca el resto de la consulta.
 */
const CAMPAIGN_KEYS = [
  'utm_source', 'utm_medium', 'utm_campaign', 'utm_term', 'utm_content', 'utm_id',
  'gclid', 'gbraid', 'wbraid'
] as const;

/** Consulta (`?utm_source=…&gclid=…`) con solo los parámetros de campaña de `search`, o `''` si no hay. */
export function campaignQuery(search: string): string {
  const source = new URLSearchParams(search);
  const kept = new URLSearchParams();
  for (const key of CAMPAIGN_KEYS) {
    const value = source.get(key)?.trim();
    if (value) kept.set(key, value);
  }
  const query = kept.toString();
  return query ? `?${query}` : '';
}
