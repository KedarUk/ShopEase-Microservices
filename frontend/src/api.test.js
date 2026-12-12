import test from 'node:test';
import assert from 'node:assert/strict';
import { api, money } from './api.js';

test('formats integer cents in USD', () => {
  assert.equal(money(2499), '$24.99');
  assert.equal(money(0), '$0.00');
});

test('sends JSON with bearer token through the API prefix', async (t) => {
  const request = t.mock.method(globalThis, 'fetch', async () => Response.json({ status: 'PAID' }));
  assert.deepEqual(await api('/orders/id/payment', {
    method: 'PUT', token: 'jwt', body: { outcome: 'APPROVE' },
  }), { status: 'PAID' });
  const [url, options] = request.mock.calls[0].arguments;
  assert.equal(url, '/api/orders/id/payment');
  assert.equal(options.headers.Authorization, 'Bearer jwt');
  assert.equal(options.method, 'PUT');
  assert.equal(options.body, '{"outcome":"APPROVE"}');
});

test('exposes the HTTP status on an API error', async (t) => {
  t.mock.method(globalThis, 'fetch', async () => new Response('', { status: 401 }));
  await assert.rejects(api('/cart', { token: 'expired' }), { status: 401 });
});
