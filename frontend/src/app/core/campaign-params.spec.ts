import { describe, expect, it } from 'vitest';
import { campaignQuery } from './campaign-params';

describe('campaignQuery', () => {
  it('keeps only campaign parameters, in a stable order', () => {
    expect(campaignQuery('?pago=resultado&utm_campaign=sem_alquiler&gclid=abc123&utm_source=google&utm_medium=cpc'))
      .toBe('?utm_source=google&utm_medium=cpc&utm_campaign=sem_alquiler&gclid=abc123');
  });

  it('returns an empty string when there is no campaign data', () => {
    expect(campaignQuery('')).toBe('');
    expect(campaignQuery('?payment_id=99&utm_source=')).toBe('');
  });

  it('encodes values safely', () => {
    expect(campaignQuery('?utm_term=cuartos%20en%20alquiler%20abancay'))
      .toBe('?utm_term=cuartos+en+alquiler+abancay');
  });
});
