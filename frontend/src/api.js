export async function api(path, { token, method = 'GET', body, signal } = {}) {
  const headers = { Accept: 'application/json' };
  if (token) headers.Authorization = 'Bearer ' + token;
  if (body !== undefined) headers['Content-Type'] = 'application/json';

  const response = await fetch('/api' + path, {
    method, headers, signal, body: body === undefined ? undefined : JSON.stringify(body),
  });
  if (!response.ok) {
    const error = new Error({
      400: 'Check the information and try again.',
      401: token ? 'Your session expired. Sign in again.' : 'Invalid email or password.',
      403: 'You do not have access to this action.',
      404: 'This item could not be found.',
      409: 'This action conflicts with the current state.',
      502: 'A service is temporarily unavailable. Try again.',
      503: 'A service is temporarily unavailable. Try again.',
    }[response.status] || 'Something went wrong. Try again.');
    error.status = response.status;
    throw error;
  }
  return response.json();
}

const usd = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' });
export const money = (cents) => usd.format(cents / 100);
