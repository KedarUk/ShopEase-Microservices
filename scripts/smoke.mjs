import assert from 'node:assert/strict';
import { randomUUID } from 'node:crypto';

const base = process.env.SHOP_URL || 'http://127.0.0.1:8080';

async function request(path, { method = 'GET', token, body, status = 200 } = {}) {
  const headers = { Accept: 'application/json' };
  if (token) headers.Authorization = 'Bearer ' + token;
  if (body) headers['Content-Type'] = 'application/json';
  const response = await fetch(new URL(path, base), {
    method, headers, signal: AbortSignal.timeout(10000), body: body ? JSON.stringify(body) : undefined,
  });
  const data = await response.text();
  assert.equal(response.status, status, method + ' ' + path + ' returned ' + data);
  return status < 400 ? JSON.parse(data) : undefined;
}

async function register() {
  const body = { email: 'smoke-' + randomUUID() + '@example.test', password: 'Smoke-test-password' };
  await request('/api/auth/register', { method: 'POST', body, status: 201 });
  return (await request('/api/auth/login', { method: 'POST', body })).token;
}

const products = await request('/api/products?q=stainless');
assert.equal(products.length, 1);
assert.equal(products[0].id, 'travel-mug');
await request('/api/cart', { status: 401 });
await request('/internal/payments/' + randomUUID(), { method: 'PUT', status: 404 });
const token = await register();
const other = await register();

await request('/api/cart/items/canvas-tote', { method: 'PUT', token, body: { quantity: 1 } });
const cleared = await request('/api/cart/items/canvas-tote', { method: 'DELETE', token });
assert.deepEqual(cleared.items, []);

async function checkoutAndPay(outcome, expected) {
  const cart = await request('/api/cart/items/travel-mug', {
    method: 'PUT', token, body: { quantity: 2 },
  });
  assert.equal(cart.totalCents, 4800);
  const order = await request('/api/orders', { method: 'POST', token, status: 201 });
  assert.equal(order.status, 'PENDING_PAYMENT');
  assert.equal(order.totalCents, 4800);
  assert.deepEqual((await request('/api/cart', { token })).items, []);
  const path = '/api/orders/' + order.id;
  await request(path, { token: other, status: 404 });
  const payment = await request(path + '/payment', { method: 'PUT', token, body: { outcome } });
  assert.equal(payment.status, expected);
  const repeated = await request(path + '/payment', {
    method: 'PUT', token, body: { outcome: outcome === 'APPROVE' ? 'DECLINE' : 'APPROVE' },
  });
  assert.equal(repeated.status, expected);
}

await checkoutAndPay('APPROVE', 'PAID');
await checkoutAndPay('DECLINE', 'DECLINED');
const history = await request('/api/orders', { token });
assert.deepEqual(new Set(history.map((order) => order.status)), new Set(['PAID', 'DECLINED']));
assert.deepEqual(await request('/api/orders', { token: other }), []);
console.log('ShopEase smoke test passed: catalog, JWT login, cart, checkout, approval, decline, replay, and account isolation.');
