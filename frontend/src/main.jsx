import React, { useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { api, money } from './api.js';
import './style.css';

const emptyCart = { items: [], totalCents: 0 };
const orderStatus = { PENDING_PAYMENT: 'Awaiting payment', PAID: 'Paid', DECLINED: 'Declined' };

function Storefront() {
  const [token, setToken] = useState(() => sessionStorage.getItem('shopease-token') || '');
  const [tab, setTab] = useState('Shop');
  const [products, setProducts] = useState([]);
  const [query, setQuery] = useState('');
  const [catalogStatus, setCatalogStatus] = useState('Loading products…');
  const [cart, setCart] = useState(emptyCart);
  const [orders, setOrders] = useState([]);
  const [loadedToken, setLoadedToken] = useState('');
  const [accountReload, setAccountReload] = useState(0);
  const [credentialsMode, setCredentialsMode] = useState('login');
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const accountLoading = Boolean(token && loadedToken !== token);
  const accountLocked = busy || accountLoading;

  function signOut() {
    sessionStorage.removeItem('shopease-token');
    setToken('');
    setLoadedToken('');
    setCart(emptyCart);
    setOrders([]);
    setTab('Shop');
    setError('');
    setNotice('');
  }

  useEffect(() => {
    const request = new AbortController();
    setCatalogStatus('Loading products…');
    api('/products?q=' + encodeURIComponent(query), { signal: request.signal })
      .then((items) => {
        setProducts(items);
        setCatalogStatus(items.length ? '' : 'No products match your search.');
      })
      .catch((failure) => {
        if (request.signal.aborted) return;
        setProducts([]);
        setCatalogStatus(failure.message);
      });
    return () => request.abort();
  }, [query]);

  useEffect(() => {
    if (!token) return;
    const request = new AbortController();
    Promise.all([
      api('/cart', { token, signal: request.signal }),
      api('/orders', { token, signal: request.signal }),
    ]).then(([cartData, history]) => {
      if (request.signal.aborted) return;
      setCart(cartData);
      setOrders(history);
      setLoadedToken(token);
    }).catch((failure) => {
      if (request.signal.aborted) return;
      if (failure.status === 401) signOut();
      setError(failure.message);
    });
    return () => request.abort();
  }, [token, accountReload]);

  async function act(action) {
    setBusy(true);
    setError('');
    setNotice('');
    try {
      await action();
    } catch (failure) {
      if (failure.status === 401 && token) signOut();
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  }

  function authenticate(event) {
    event.preventDefault();
    const body = Object.fromEntries(new FormData(event.currentTarget));
    act(async () => {
      try {
        const session = await api('/auth/' + credentialsMode, { method: 'POST', body });
        sessionStorage.setItem('shopease-token', session.token);
        setToken(session.token);
        setTab('Shop');
      } catch (failure) {
        if (failure.status === 409) failure.message = 'That email is already registered.';
        throw failure;
      }
    });
  }

  function changeQuantity(id, quantity) {
    if (!token) {
      setTab('Account');
      setNotice('Sign in to save items to your cart.');
      return;
    }
    act(async () => {
      const options = quantity === 0 ? { method: 'DELETE' } : { method: 'PUT', body: { quantity } };
      setCart(await api('/cart/items/' + id, { token, ...options }));
      if (tab === 'Shop') setNotice('Cart updated.');
    });
  }

  function checkout() {
    act(async () => {
      const order = await api('/orders', { token, method: 'POST' });
      setOrders((history) => [order, ...history]);
      setCart(emptyCart);
      setTab('Orders');
      setNotice('Order created. Choose a simulated payment result below.');
    });
  }

  function pay(id, outcome) {
    act(async () => {
      const order = await api('/orders/' + id + '/payment', { token, method: 'PUT', body: { outcome } });
      setOrders((history) => history.map((entry) => entry.id === id ? order : entry));
    });
  }

  const itemCount = cart.items.reduce((count, item) => count + item.quantity, 0);
  return <>
    <header>
      <div className="bar">
        <a className="brand" href="#main" onClick={() => setTab('Shop')}>ShopEase</a>
        <nav aria-label="Store">
          {['Shop', 'Cart', 'Orders', 'Account'].map((page) => (
            <button key={page} onClick={() => setTab(page)} disabled={busy}
              aria-current={page === tab ? 'page' : undefined}>
              {page === 'Cart' ? 'Cart (' + itemCount + ')' : page}
            </button>
          ))}
        </nav>
      </div>
    </header>
    <main id="main">
      {error && <p role="alert" className="error">{error}</p>}
      {accountLoading && !error && <p role="status">Loading your cart and orders…</p>}
      {accountLoading && error && <button onClick={() => {
        setError('');
        setAccountReload((count) => count + 1);
      }}>Retry loading your account</button>}
      {notice && <p role="status" className="notice">{notice}</p>}
      {tab === 'Shop' && <>
        <div className="page-heading">
          <h1>Shop</h1>
          <label>Search products
            <input type="search" value={query} maxLength={100} onChange={(event) => setQuery(event.target.value)} />
          </label>
        </div>
        {catalogStatus && <p role="status">{catalogStatus}</p>}
        {!catalogStatus && <div className="grid">
          {products.map((product) => {
            const quantity = cart.items.find((item) => item.productId === product.id)?.quantity || 0;
            return <article key={product.id}>
              <p className="category">{product.category}</p>
              <h2>{product.name}</h2>
              <p>{product.description}</p>
              <div className="card-footer">
                <strong>{money(product.priceCents)}</strong>
                <button disabled={accountLocked || quantity >= 99}
                  onClick={() => changeQuantity(product.id, quantity + 1)}>Add to cart</button>
              </div>
            </article>;
          })}
        </div>}
      </>}
      {tab === 'Cart' && <>
        <h1>Your cart</h1>
        {!token && <button onClick={() => setTab('Account')}>Sign in to view your cart</button>}
        {token && !accountLoading && cart.items.length === 0 && <p>Your cart is empty.</p>}
        {token && cart.items.length > 0 && <section className="panel">
          <ul className="lines">
            {cart.items.map((item) => <li key={item.productId}>
              <span><strong>{item.name}</strong><br />{money(item.priceCents)} each</span>
              <div className="controls">
                <button aria-label={'Decrease ' + item.name} disabled={accountLocked || item.quantity <= 1}
                  onClick={() => changeQuantity(item.productId, item.quantity - 1)}>−</button>
                <output aria-label={'Quantity for ' + item.name}>{item.quantity}</output>
                <button aria-label={'Increase ' + item.name} disabled={accountLocked || item.quantity >= 99}
                  onClick={() => changeQuantity(item.productId, item.quantity + 1)}>+</button>
                <button className="secondary" disabled={accountLocked}
                  onClick={() => changeQuantity(item.productId, 0)}>Remove</button>
              </div>
            </li>)}
          </ul>
          <div className="card-footer"><strong>Total {money(cart.totalCents)}</strong>
            <button disabled={accountLocked} onClick={checkout}>Place order</button>
          </div>
        </section>}
      </>}
      {tab === 'Orders' && <>
        <h1>Your orders</h1>
        {!token && <button onClick={() => setTab('Account')}>Sign in to view your orders</button>}
        {token && !accountLoading && orders.length === 0 && <p>You have no orders yet.</p>}
        {orders.map((order) => <article className="order" key={order.id}>
          <div className="page-heading"><h2>{new Date(order.createdAt).toLocaleString()}</h2>
            <strong>{orderStatus[order.status]}</strong>
          </div>
          <p className="order-id">Order {order.id}</p>
          <ul className="lines">
            {order.items.map((item) => <li key={item.productId}>
              <span>{item.quantity} × {item.name}</span><span>{money(item.priceCents * item.quantity)}</span>
            </li>)}
          </ul>
          <div className="card-footer"><strong>Total {money(order.totalCents)}</strong>
            {order.status === 'PENDING_PAYMENT' && <div className="controls">
              <button disabled={accountLocked} onClick={() => pay(order.id, 'APPROVE')}>Simulate approval</button>
              <button className="secondary" disabled={accountLocked} onClick={() => pay(order.id, 'DECLINE')}>
                Simulate decline
              </button>
            </div>}
          </div>
        </article>)}
      </>}
      {tab === 'Account' && <>
        <h1>{token ? 'Your account' : credentialsMode === 'login' ? 'Sign in' : 'Create an account'}</h1>
        {token ? <button onClick={signOut} disabled={busy}>Sign out</button> :
          <form className="panel account" onSubmit={authenticate}>
            <label>Email<input type="email" name="email" autoComplete="email" maxLength={254} required /></label>
            <label>Password
              <input type="password" name="password" minLength={8} maxLength={72} required
                autoComplete={credentialsMode === 'login' ? 'current-password' : 'new-password'} />
            </label>
            <button disabled={busy}>{credentialsMode === 'login' ? 'Sign in' : 'Register'}</button>
            <button type="button" className="secondary" disabled={busy} onClick={() => {
              setError('');
              setCredentialsMode(credentialsMode === 'login' ? 'register' : 'login');
            }}>{credentialsMode === 'login' ? 'Create an account' : 'Back to sign in'}</button>
          </form>}
      </>}
    </main>
  </>;
}

createRoot(document.getElementById('root')).render(<Storefront />);
