'use strict';

(() => {
    const API = '/api';
    const CATEGORY_FIELD = {
        CLOTHES: ['size', 'Size'],
        ELECTRONICS: ['warrantyMonths', 'Warranty (months)'],
        FURNITURE: ['material', 'Material'],
        TOYS: ['minAge', 'Minimum age'],
    };

    // Credentials live only in this object: never in URLs, logs, cookies, localStorage or sessionStorage.
    const state = {
        auth: null,              // "Basic ..." header value
        user: null,              // AppUserResponse from /api/me
        cart: new Map(),         // productId -> { product, quantity }
        products: new Map(),     // productId -> ProductResponse (names for order history)
        page: 0,
        size: 12,
        totalPages: 0,
        placingOrder: false,
        view: 'shop',
    };

    const $ = (id) => document.getElementById(id);

    // ---------- small helpers ----------

    function el(tag, attrs = {}, ...children) {
        const node = document.createElement(tag);
        for (const [key, value] of Object.entries(attrs)) {
            if (value === null || value === undefined || value === false) continue;
            if (key === 'class') node.className = value;
            else if (key.startsWith('on')) node.addEventListener(key.slice(2), value);
            else node.setAttribute(key, value === true ? '' : String(value));
        }
        for (const child of children.flat()) {
            if (child === null || child === undefined || child === false) continue;
            node.append(child instanceof Node ? child : document.createTextNode(String(child)));
        }
        return node;
    }

    const loading = (text = 'Loading…') => el('p', { class: 'muted' }, text);
    const errorText = (text) => el('p', { class: 'error-text' }, text);

    function money(value, currency = 'OMR') {
        const digits = currency === 'OMR' ? 3 : 2;
        return `${Number(value).toFixed(digits)} ${currency}`;
    }

    function label(category) {
        return category ? category.charAt(0) + category.slice(1).toLowerCase() : '';
    }

    function formatDate(value) {
        return value ? new Date(value).toLocaleString() : '—';
    }

    function stockBadge(stock) {
        if (stock < 1) return el('span', { class: 'badge out' }, 'Out of stock');
        if (stock < 5) return el('span', { class: 'badge low' }, `Only ${stock} left`);
        return el('span', { class: 'badge ok' }, `${stock} in stock`);
    }

    function toBase64(text) {
        const bytes = new TextEncoder().encode(text);
        let binary = '';
        bytes.forEach((b) => { binary += String.fromCharCode(b); });
        return btoa(binary);
    }

    let noticeTimer = null;
    function notify(message, kind = 'info') {
        const box = $('notice');
        box.textContent = message;
        box.className = `notice ${kind}`;
        box.hidden = false;
        clearTimeout(noticeTimer);
        if (kind !== 'error') noticeTimer = setTimeout(() => { box.hidden = true; }, 6000);
    }

    // ---------- API ----------

    class ApiError extends Error {
        constructor(status, message) {
            super(message);
            this.status = status;
        }
    }

    const DEFAULT_MESSAGES = {
        400: 'The request was not valid.',
        401: 'Please sign in again.',
        403: 'Your account is not allowed to do that.',
        404: 'Not found.',
        409: 'Not enough stock for this order.',
        500: 'The server had a problem. Please try again.',
    };

    async function api(path, { method = 'GET', body, auth = true, raw = false, accept = 'application/json' } = {}) {
        const headers = {
            Accept: accept,
            'X-Requested-With': 'XMLHttpRequest',   // stops the browser's own Basic-auth pop-up
        };
        if (body !== undefined) headers['Content-Type'] = 'application/json';
        if (auth && state.auth) headers.Authorization = state.auth;

        let response;
        try {
            response = await fetch(API + path, {
                method,
                headers,
                body: body === undefined ? undefined : JSON.stringify(body),
                credentials: 'omit',
                cache: 'no-store',
            });
        } catch (networkError) {
            throw new ApiError(0, 'Cannot reach the Bazaar API. Is the server running?');
        }

        if (!response.ok) {
            let message = DEFAULT_MESSAGES[response.status] || `Request failed (HTTP ${response.status}).`;
            try {
                const error = await response.json();          // ErrorResponse from the API
                if (error && error.message) message = error.message;
            } catch (ignored) { /* body was not JSON */ }
            throw new ApiError(response.status, message);
        }

        if (raw) return response;
        if (response.status === 204) return null;
        return response.json();
    }

    function handleError(error) {
        if (error.status === 401 && state.auth) {
            signOut();
            notify('Your sign-in is no longer valid. Please sign in again.', 'error');
            return;
        }
        notify(error.message, 'error');
    }

    // ---------- views ----------

    function showView(name) {
        state.view = name;
        for (const section of document.querySelectorAll('.view')) {
            section.hidden = section.id !== `view-${name}`;
        }
        const activeTab = name === 'product' ? 'shop' : name;
        for (const tab of document.querySelectorAll('.tab')) {
            tab.classList.toggle('active', tab.dataset.view === activeTab);
        }
        if (name === 'cart') renderCart();
        if (name === 'orders') loadOrders();
    }

    // ---------- account ----------

    function renderAccount() {
        const signedIn = Boolean(state.user);
        $('signin-form').hidden = signedIn;
        $('signed-in').hidden = !signedIn;
        $('orders-tab').hidden = !signedIn;
        $('user-label').textContent = signedIn
            ? `${state.user.fullName || state.user.email} · ${label(state.user.role)}`
            : '';
    }

    async function onSignIn(event) {
        event.preventDefault();
        const form = event.currentTarget;
        const button = form.querySelector('button[type="submit"]');
        const email = $('signin-email').value.trim();
        const passwordInput = $('signin-password');
        const password = passwordInput.value;
        passwordInput.value = '';                 // don't keep the password in the page

        button.disabled = true;
        state.auth = 'Basic ' + toBase64(`${email}:${password}`);
        try {
            state.user = await api('/me');
            renderAccount();
            const extra = state.user.role === 'CUSTOMER'
                ? ''
                : ' Only customer accounts can place orders here.';
            notify(`Signed in as ${state.user.email}.${extra}`, 'success');
            if (state.view === 'cart') renderCart();
        } catch (error) {
            state.auth = null;
            state.user = null;
            renderAccount();
            notify(error.status === 401
                ? 'Wrong email or password, or the account is disabled.'
                : error.message, 'error');
        } finally {
            button.disabled = false;
        }
    }

    function signOut() {
        state.auth = null;
        state.user = null;
        state.cart.clear();
        $('signin-form').reset();
        $('orders-list').replaceChildren();
        $('invoice-panel').replaceChildren();
        $('invoice-panel').hidden = true;
        renderAccount();
        updateCartCount();
        if (state.view === 'orders' || state.view === 'cart') showView('shop');
    }

    // ---------- catalog ----------

    function readFilters() {
        const params = new URLSearchParams();
        const q = $('f-q').value.trim();
        const category = $('f-category').value;
        const min = $('f-min').value;
        const max = $('f-max').value;
        if (q) params.set('q', q);
        if (category) params.set('category', category);
        if (min !== '') params.set('minPrice', min);
        if (max !== '') params.set('maxPrice', max);
        params.set('page', String(state.page));
        params.set('size', String(state.size));
        params.set('sort', $('f-sort').value);
        return { params, min, max };
    }

    async function loadProducts() {
        const { params, min, max } = readFilters();
        if (min !== '' && max !== '' && Number(min) > Number(max)) {
            notify('Minimum price must not be higher than maximum price.', 'error');
            return;
        }

        const grid = $('products');
        grid.replaceChildren(loading('Loading products…'));
        $('result-info').textContent = '';

        try {
            const page = await api('/products?' + params.toString(), { auth: false });
            const meta = page.page || page;            // works with both Page JSON shapes
            const items = page.content || [];
            state.totalPages = meta.totalPages || 0;

            items.forEach((p) => state.products.set(p.id, p));

            if (items.length === 0) {
                grid.replaceChildren(el('p', { class: 'muted' }, 'No products match your search.'));
            } else {
                grid.replaceChildren(...items.map(productCard));
            }
            $('result-info').textContent = `${meta.totalElements ?? items.length} product(s) found`;
            $('page-info').textContent = state.totalPages > 0
                ? `Page ${state.page + 1} of ${state.totalPages}`
                : '';
            $('prev-page').disabled = state.page <= 0;
            $('next-page').disabled = state.page + 1 >= state.totalPages;
        } catch (error) {
            grid.replaceChildren(errorText(error.message));
            $('prev-page').disabled = true;
            $('next-page').disabled = true;
            if (error.status !== 0) handleError(error);
        }
    }

    function productCard(p) {
        return el('article', { class: 'card' },
            el('h3', {}, p.name),
            el('p', { class: 'muted' }, `${label(p.category)} · ${p.vendorShopName || ''}`),
            el('p', { class: 'price' }, money(p.price, p.currency)),
            stockBadge(p.stock),
            el('div', { class: 'actions' },
                el('button', { type: 'button', class: 'secondary', onclick: () => openProduct(p.id) }, 'Details'),
                el('button', { type: 'button', disabled: p.stock < 1, onclick: () => addToCart(p, 1) }, 'Add to cart')));
    }

    async function openProduct(id) {
        showView('product');
        const view = $('view-product');
        const back = el('button', { type: 'button', class: 'link', onclick: () => showView('shop') }, '← Back to products');
        view.replaceChildren(back, loading());

        try {
            const p = await api('/products/' + encodeURIComponent(id), { auth: false });
            state.products.set(p.id, p);
            const field = CATEGORY_FIELD[p.category];
            const qty = el('input', {
                type: 'number', min: '1', max: String(Math.max(p.stock, 1)), value: '1',
                'aria-label': 'Quantity', disabled: p.stock < 1,
            });

            view.replaceChildren(back, el('article', { class: 'detail' },
                el('h2', {}, p.name),
                el('p', { class: 'muted' }, `${label(p.category)} · sold by ${p.vendorShopName || 'unknown shop'}`),
                el('p', { class: 'price' }, money(p.price, p.currency)),
                p.description ? el('p', {}, p.description) : null,
                field && p[field[0]] !== null && p[field[0]] !== undefined
                    ? el('p', {}, `${field[1]}: ${p[field[0]]}`) : null,
                stockBadge(p.stock),
                el('div', { class: 'actions' },
                    el('label', {}, 'Quantity ', qty),
                    el('button', {
                        type: 'button', disabled: p.stock < 1,
                        onclick: () => addToCart(p, parseInt(qty.value, 10) || 1),
                    }, 'Add to cart'))));
        } catch (error) {
            view.replaceChildren(back, errorText(error.status === 404
                ? 'This product no longer exists.' : error.message));
        }
    }

    // ---------- cart ----------

    function updateCartCount() {
        let count = 0;
        state.cart.forEach((line) => { count += line.quantity; });
        $('cart-count').textContent = String(count);
    }

    function addToCart(product, quantity) {
        const current = state.cart.get(product.id);
        let wanted = (current ? current.quantity : 0) + quantity;
        if (wanted > product.stock) {
            wanted = product.stock;
            notify(`Only ${product.stock} of "${product.name}" in stock.`, 'error');
        } else {
            notify(`Added "${product.name}" to the cart.`, 'success');
        }
        if (wanted < 1) return;
        state.cart.set(product.id, { product, quantity: wanted });
        updateCartCount();
    }

    function setQuantity(productId, rawValue) {
        const line = state.cart.get(productId);
        if (!line) return;
        let quantity = parseInt(rawValue, 10);
        if (!Number.isFinite(quantity) || quantity < 1) quantity = 1;
        if (quantity > line.product.stock) {
            quantity = line.product.stock;
            notify(`Only ${line.product.stock} of "${line.product.name}" in stock.`, 'error');
        }
        line.quantity = quantity;
        updateCartCount();
        renderCart();
    }

    function removeFromCart(productId) {
        state.cart.delete(productId);
        updateCartCount();
        renderCart();
    }

    function renderCart() {
        const view = $('view-cart');
        if (state.cart.size === 0) {
            view.replaceChildren(
                el('h2', {}, 'Your cart'),
                el('p', { class: 'muted' }, 'Your cart is empty.'),
                el('button', { type: 'button', class: 'secondary', onclick: () => showView('shop') }, 'Browse products'));
            return;
        }

        let subtotal = 0;
        const rows = [...state.cart.entries()].map(([id, line]) => {
            const lineTotal = Number(line.product.price) * line.quantity;
            subtotal += lineTotal;
            return el('tr', {},
                el('td', {}, line.product.name),
                el('td', {}, money(line.product.price)),
                el('td', {}, el('input', {
                    type: 'number', min: '1', max: String(line.product.stock), value: String(line.quantity),
                    'aria-label': `Quantity of ${line.product.name}`,
                    onchange: (event) => setQuantity(id, event.target.value),
                })),
                el('td', {}, money(lineTotal)),
                el('td', {}, el('button', { type: 'button', class: 'link', onclick: () => removeFromCart(id) }, 'Remove')));
        });

        const canOrder = state.user && state.user.role === 'CUSTOMER';
        const placeButton = el('button', {
            type: 'button', id: 'place-order',
            disabled: !canOrder || state.placingOrder,
            onclick: (event) => placeOrder(event.currentTarget),
        }, state.placingOrder ? 'Placing order…' : 'Place order');

        let hint = null;
        if (!state.user) hint = el('p', { class: 'muted' }, 'Sign in with a customer account to place your order.');
        else if (!canOrder) hint = el('p', { class: 'muted' }, 'Only customer accounts can place orders.');

        view.replaceChildren(
            el('h2', {}, 'Your cart'),
            el('table', { class: 'table' },
                el('thead', {}, el('tr', {},
                    el('th', {}, 'Product'), el('th', {}, 'Unit price'), el('th', {}, 'Quantity'),
                    el('th', {}, 'Line total'), el('th', {}, ''))),
                el('tbody', {}, rows)),
            el('p', { class: 'total' }, `Estimated subtotal: ${money(subtotal)}`),
            el('p', { class: 'muted' }, 'Category fees and 5% VAT are added on the invoice.'),
            hint,
            el('div', { class: 'actions' }, placeButton));
    }

    async function placeOrder(button) {
        if (state.placingOrder) return;                       // no duplicate submissions
        if (!state.user) {
            notify('Please sign in first.', 'error');
            return;
        }
        const items = [...state.cart.values()].map((line) => ({
            productId: line.product.id,
            quantity: line.quantity,
        }));
        if (items.length === 0) return;

        state.placingOrder = true;
        button.disabled = true;
        button.textContent = 'Placing order…';

        try {
            const order = await api('/orders', { method: 'POST', body: { items } });
            state.cart.clear();
            updateCartCount();
            notify('Order placed. Your invoice is ready.', 'success');
            showView('orders');
            if (order.invoiceId) openInvoice(order.invoiceId);
        } catch (error) {
            if (error.status === 409) {
                notify(`${error.message} The cart now shows the latest stock.`, 'error');
                await refreshCartStock();
            } else {
                handleError(error);
            }
        } finally {
            state.placingOrder = false;
            if (state.view === 'cart') renderCart();
        }
    }

    async function refreshCartStock() {
        await Promise.all([...state.cart.keys()].map(async (id) => {
            try {
                const fresh = await api('/products/' + encodeURIComponent(id), { auth: false });
                const line = state.cart.get(id);
                if (!line) return;
                line.product = fresh;
                if (fresh.stock < 1) state.cart.delete(id);
                else if (line.quantity > fresh.stock) line.quantity = fresh.stock;
            } catch (error) {
                if (error.status === 404) state.cart.delete(id);
            }
        }));
        updateCartCount();
    }

    // ---------- orders and invoices ----------

    async function ensureProductNames(ids) {
        const missing = [...new Set(ids)].filter((id) => !state.products.has(id));
        await Promise.all(missing.map(async (id) => {
            try {
                state.products.set(id, await api('/products/' + encodeURIComponent(id), { auth: false }));
            } catch (ignored) {
                state.products.set(id, { id, name: '(product no longer listed)' });
            }
        }));
    }

    async function loadOrders() {
        const list = $('orders-list');
        if (!state.user) {
            list.replaceChildren(el('p', { class: 'muted' }, 'Sign in to see your orders.'));
            return;
        }
        list.replaceChildren(loading('Loading your orders…'));

        try {
            const orders = await api('/orders');
            await ensureProductNames(orders.flatMap((o) => o.items.map((i) => i.productId)));
            if (orders.length === 0) {
                list.replaceChildren(el('h2', {}, 'My orders'), el('p', { class: 'muted' }, 'You have no orders yet.'));
                return;
            }
            list.replaceChildren(el('h2', {}, 'My orders'), ...orders.map(orderCard));
        } catch (error) {
            list.replaceChildren(errorText(error.message));
            handleError(error);
        }
    }

    function orderCard(order) {
        let total = 0;
        const rows = order.items.map((item) => {
            total += Number(item.lineTotal);
            const product = state.products.get(item.productId);
            return el('tr', {},
                el('td', {}, product ? product.name : item.productId),
                el('td', {}, String(item.quantity)),
                el('td', {}, money(item.unitPrice)),
                el('td', {}, money(item.lineTotal)));
        });

        return el('article', { class: 'panel' },
            el('div', { class: 'order-head' },
                el('strong', {}, `Order ${order.id.slice(0, 8)}`),
                el('span', { class: 'muted' }, formatDate(order.placedAt)),
                el('span', { class: `badge status-${String(order.status).toLowerCase()}` }, order.status)),
            el('table', { class: 'table' },
                el('thead', {}, el('tr', {},
                    el('th', {}, 'Product'), el('th', {}, 'Qty'), el('th', {}, 'Unit price'), el('th', {}, 'Line total'))),
                el('tbody', {}, rows)),
            el('p', { class: 'total' }, `Items total: ${money(total)}`),
            order.invoiceId
                ? el('button', { type: 'button', class: 'secondary', onclick: () => openInvoice(order.invoiceId) }, 'View invoice')
                : el('p', { class: 'muted' }, 'No invoice for this order.'));
    }

    async function openInvoice(invoiceId) {
        const panel = $('invoice-panel');
        panel.hidden = false;
        panel.replaceChildren(loading('Loading invoice…'));

        try {
            const invoice = await api('/invoices/' + encodeURIComponent(invoiceId));
            const row = (name, value) => [el('dt', {}, name), el('dd', {}, value)];
            panel.replaceChildren(
                el('h3', {}, `Invoice ${invoice.invoiceNumber}`),
                el('dl', { class: 'invoice' },
                    row('Issued', formatDate(invoice.issuedAt)),
                    row('Subtotal', money(invoice.subtotal)),
                    row('Category fees', money(invoice.fees)),
                    row('VAT (5%)', money(invoice.vat)),
                    row('Total', money(invoice.total))),
                el('div', { class: 'actions' },
                    el('button', { type: 'button', onclick: (event) => downloadInvoice(invoice, event.currentTarget) }, 'Download .txt'),
                    el('button', { type: 'button', class: 'secondary', onclick: closeInvoice }, 'Close')));
            panel.scrollIntoView({ behavior: 'smooth', block: 'start' });
        } catch (error) {
            panel.replaceChildren(errorText(error.message));
            handleError(error);
        }
    }

    function closeInvoice() {
        $('invoice-panel').hidden = true;
        $('invoice-panel').replaceChildren();
    }

    function fileNameFrom(disposition) {
        const match = /filename="?([^";]+)"?/i.exec(disposition || '');
        return match ? match[1] : null;
    }

    async function downloadInvoice(invoice, button) {
        button.disabled = true;
        try {
            const response = await api(`/invoices/${encodeURIComponent(invoice.id)}/download`,
                { raw: true, accept: 'text/plain, */*' });
            const blob = await response.blob();
            const name = fileNameFrom(response.headers.get('Content-Disposition')) || `${invoice.invoiceNumber}.txt`;
            const url = URL.createObjectURL(blob);
            const link = el('a', { href: url, download: name });
            document.body.append(link);
            link.click();
            link.remove();
            setTimeout(() => URL.revokeObjectURL(url), 1000);
        } catch (error) {
            handleError(error);
        } finally {
            button.disabled = false;
        }
    }

    // ---------- start ----------

    function init() {
        for (const tab of document.querySelectorAll('.tab')) {
            tab.addEventListener('click', () => showView(tab.dataset.view));
        }
        $('signin-form').addEventListener('submit', onSignIn);
        $('signout-btn').addEventListener('click', () => {
            signOut();
            notify('Signed out.', 'info');
        });
        $('filters').addEventListener('submit', (event) => {
            event.preventDefault();
            state.page = 0;
            loadProducts();
        });
        $('f-reset').addEventListener('click', () => {
            $('filters').reset();
            state.page = 0;
            loadProducts();
        });
        $('prev-page').addEventListener('click', () => {
            if (state.page > 0) { state.page -= 1; loadProducts(); }
        });
        $('next-page').addEventListener('click', () => {
            if (state.page + 1 < state.totalPages) { state.page += 1; loadProducts(); }
        });

        renderAccount();
        updateCartCount();
        loadProducts();
    }

    document.addEventListener('DOMContentLoaded', init);
})();