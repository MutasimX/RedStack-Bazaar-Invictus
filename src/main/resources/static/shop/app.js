'use strict';

(() => {
    const API = '/api';
    const CATEGORY_FIELD = {
        CLOTHES: ['size', 'Size'],
        ELECTRONICS: ['warrantyMonths', 'Warranty (months)'],
        FURNITURE: ['material', 'Material'],
        TOYS: ['minAge', 'Minimum age'],
    };
    const CATEGORY_ICON = { CLOTHES: '👕', ELECTRONICS: '🎧', FURNITURE: '🪑', TOYS: '🧸' };
    const VIEW_TITLES = { shop: 'Shop', product: 'Product', cart: 'Cart', orders: 'Orders', account: 'My account', sell: 'All Products', inventory: 'Inventory', admin: 'Admin', scanner: 'Scanner' };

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
        catalog: null,           // every product, for pickers and the seller list
        sellShop: '',
        myShop: null,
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
        for (const child of children.flat(Infinity)) {
            if (child === null || child === undefined || child === false) continue;
            node.append(child instanceof Node ? child : document.createTextNode(String(child)));
        }
        return node;
    }

    const spinner = () => el('span', { class: 'spinner' });

    const loading = (text = 'Loading…') =>
        el('div', { class: 'loading-row' }, spinner(), el('span', {}, text));

    // One component for empty and error states: icon, title, explanation, and a next step.
    function stateBox({ icon = 'ℹ️', title, text, actions = [], kind = '' }) {
        return el('div', { class: `state ${kind}` },
            el('span', { class: 'state-icon' }, icon),
            title ? el('h3', {}, title) : null,
            text ? el('p', { class: 'muted' }, text) : null,
            actions.length ? el('div', { class: 'actions' }, actions) : null);
    }

    const errorText = (text, retry) => stateBox({
        icon: '⚠️', title: 'Something went wrong', text, kind: 'error',
        actions: retry ? [el('button', { type: 'button', class: 'secondary', onclick: retry }, 'Try again')] : [],
    });

    function skeletonCards(count) {
        return Array.from({ length: count }, () => el('div', { class: 'card skeleton' },
            el('div', { class: 'sk sk-media' }),
            el('div', { class: 'sk-body' },
                el('div', { class: 'sk sk-line' }), el('div', { class: 'sk sk-title' }), el('div', { class: 'sk sk-line' }),
                el('div', { class: 'sk-foot' }, el('div', { class: 'sk sk-price' }), el('div', { class: 'sk sk-btn' })))));
    }

    function money(value, currency = 'OMR') {
        const digits = currency === 'OMR' ? 3 : 2;
        return `${Number(value).toFixed(digits)} ${currency}`;
    }

    function priceEl(value, currency = 'OMR', cls = 'price') {
        const digits = currency === 'OMR' ? 3 : 2;
        return el('p', { class: cls },
            Number(value).toFixed(digits), el('span', { class: 'currency' }, currency));
    }

    function label(category) {
        return category ? category.charAt(0) + category.slice(1).toLowerCase() : '';
    }

    const icon = (category) => CATEGORY_ICON[category] || '📦';
    const mediaClass = (category) => `media-${category ? category.toLowerCase() : 'other'}`;

    function categoryTag(category) {
        if (!category) return null;
        return el('span', { class: 'cat' }, el('span', {}, icon(category)), label(category));
    }

    function thumb(product) {
        const category = product && product.category;
        return el('span', { class: `thumb ${mediaClass(category)}` }, icon(category));
    }

    function formatDate(value) {
        return value ? new Date(value).toLocaleString() : '—';
    }

    function shortDate(value) {
        return value
            ? new Date(value).toLocaleDateString(undefined, { day: 'numeric', month: 'short', year: 'numeric' })
            : '—';
    }

    function stockBadge(stock) {
        if (stock < 1) return el('span', { class: 'badge out' }, 'Sold out');
        if (stock < 5) return el('span', { class: 'badge low' }, `Only ${stock} left`);
        return el('span', { class: 'badge ok' }, `${stock} in stock`);
    }

    function toBase64(text) {
        const bytes = new TextEncoder().encode(text);
        let binary = '';
        bytes.forEach((b) => { binary += String.fromCharCode(b); });
        return btoa(binary);
    }

    // − [n] + control. onChange gets the new value, already kept between 1 and max.
    function stepper(value, max, onChange, disabled = false) {
        const input = el('input', {
            type: 'number', min: '1', max: String(Math.max(max, 1)), value: String(value),
            inputmode: 'numeric', disabled,
        });
        const clamp = (n) => Math.min(Math.max(Number.isFinite(n) ? n : 1, 1), Math.max(max, 1));
        const minus = el('button', { type: 'button', onclick: () => set((parseInt(input.value, 10) || 1) - 1) }, '−');
        const plus = el('button', { type: 'button', onclick: () => set((parseInt(input.value, 10) || 1) + 1) }, '+');
        const refresh = (n) => { minus.disabled = disabled || n <= 1; plus.disabled = disabled || n >= max; };
        const set = (n) => { const v = clamp(n); input.value = String(v); refresh(v); if (onChange) onChange(v); };
        input.addEventListener('change', () => set(parseInt(input.value, 10)));
        refresh(value);
        const wrap = el('div', { class: 'stepper' }, minus, input, plus);
        wrap.input = input;
        return wrap;
    }

    // Shows a short busy label on a button and restores it afterwards.
    function setBusy(button, busy, busyText) {
        if (!button) return;
        if (busy) {
            button.dataset.label = button.textContent;
            button.disabled = true;
            button.replaceChildren(spinner(), busyText);
        } else {
            button.disabled = false;
            if (button.dataset.label !== undefined) button.textContent = button.dataset.label;
        }
    }

    // Brief "Added ✓" confirmation on the button that was pressed.
    function flashDone(button, text = 'Added ✓') {
        if (!button || !button.isConnected) return;
        const original = button.textContent;
        button.classList.add('is-done');
        button.textContent = text;
        setTimeout(() => {
            if (!button.isConnected) return;
            button.classList.remove('is-done');
            button.textContent = original;
        }, 1400);
    }

    let noticeTimer = null;
    function notify(message, kind = 'info') {
        const box = $('notice');
        box.className = `notice ${kind}`;
        box.replaceChildren(
            el('span', { class: 'notice-text' }, message),
            el('button', { type: 'button', class: 'notice-close', title: 'Dismiss', onclick: () => { box.hidden = true; } }, '×'));
        box.hidden = false;
        clearTimeout(noticeTimer);
        noticeTimer = setTimeout(() => { box.hidden = true; }, kind === 'error' ? 10000 : 4000);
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
        const changed = state.view !== name;
        state.view = name;
        for (const section of document.querySelectorAll('.view')) {
            section.hidden = section.id !== `view-${name}`;
        }
        const activeTab = name === 'product' ? 'shop' : name;
        for (const tab of document.querySelectorAll('.tab')) {
            tab.classList.toggle('active', tab.dataset.view === activeTab);
        }
        document.title = `RedStack Bazaar · ${VIEW_TITLES[name] || 'Shop'}`;
        if (changed) window.scrollTo({ top: 0 });
        if (name === 'cart') renderCart();
        if (name === 'orders') loadOrders();
        if (name === 'account') renderAccountView();
        if (name === 'sell') renderSell();
        if (name === 'inventory') renderInventory();
        if (name === 'admin') renderAdmin();
        if (name === 'scanner') renderScanner();
    }

    // ---------- account ----------

    function toggleSignIn(open) {
        const wrap = $('signin-wrap');
        const next = open === undefined ? !wrap.classList.contains('open') : open;
        wrap.classList.toggle('open', next);
        if (next) $('signin-email').focus();
    }

    function renderAccount() {
        const signedIn = Boolean(state.user);
        $('signin-wrap').hidden = signedIn;
        $('signin-form').hidden = signedIn;
        $('signed-in').hidden = !signedIn;
        const role = signedIn ? state.user.role : null;
        $('orders-tab').hidden = !signedIn || role === 'STAFF';
        $('orders-tab').textContent = { CUSTOMER: 'My orders', VENDOR: 'Shop orders', ADMIN: 'All orders' }[role] || 'My orders';
        for (const tab of document.querySelectorAll('.tab[data-roles]')) {
            tab.hidden = !signedIn || !tab.dataset.roles.split(' ').includes(role);
        }
        if (!signedIn) setAuthMode('signin');
        if (signedIn) {
            toggleSignIn(false);
            const name = state.user.fullName || state.user.email;
            $('user-avatar').textContent = name.trim().charAt(0).toUpperCase();
            $('user-label').replaceChildren(el('strong', {}, name), label(state.user.role));
        } else {
            $('user-avatar').textContent = '';
            $('user-label').replaceChildren();
        }
    }

    async function onSignIn(event) {
        event.preventDefault();
        const form = event.currentTarget;
        const button = form.querySelector('button[type="submit"]');
        const email = $('signin-email').value.trim();
        const passwordInput = $('signin-password');
        const password = passwordInput.value;
        passwordInput.value = '';                 // don't keep the password in the page
        await signIn(email, password, button);
    }

    async function signIn(email, password, button) {
        setBusy(button, true, 'Signing in…');
        state.auth = 'Basic ' + toBase64(`${email}:${password}`);
        try {
            state.user = await api('/me');
            renderAccount();
            const extra = state.user.role === 'CUSTOMER'
                ? ''
                : ' Only customer accounts can place orders here.';
            notify(`Welcome, ${state.user.fullName || state.user.email}.${extra}`, 'success');
            if (state.view === 'cart') renderCart();
            else if (state.view === 'scanner') renderScanner();
        } catch (error) {
            state.auth = null;
            state.user = null;
            renderAccount();
            notify(error.status === 401
                ? 'Wrong email or password, or the account is disabled.'
                : error.message, 'error');
        } finally {
            setBusy(button, false);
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
        $('order-detail').replaceChildren();
        $('order-detail').hidden = true;
        state.myShop = null;
        for (const id of ['view-account', 'view-sell', 'view-inventory', 'view-admin']) $(id).replaceChildren();
        renderAccount();
        updateCartCount();
        if (['orders', 'cart', 'account', 'sell', 'inventory', 'admin'].includes(state.view)) showView('shop');
        else if (state.view === 'scanner') renderScanner();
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
        return { params, q, category, min, max, filtered: Boolean(q || category || min !== '' || max !== '') };
    }

    function syncChips() {
        const value = $('f-category').value;
        for (const chip of document.querySelectorAll('.chip')) {
            chip.classList.toggle('active', chip.dataset.category === value);
        }
    }

    function resetFilters() {
        $('filters').reset();
        syncChips();
        state.page = 0;
        loadProducts();
    }

    async function loadProducts() {
        const { params, q, category, min, max, filtered } = readFilters();
        if (min !== '' && max !== '' && Number(min) > Number(max)) {
            notify('Minimum price must not be higher than maximum price.', 'error');
            return;
        }

        $('results-title').textContent = q
            ? `Results for “${q}”`
            : (category ? `${icon(category)} ${label(category)}` : 'All products');

        const grid = $('products');
        grid.replaceChildren(...skeletonCards(8));
        $('result-info').textContent = 'Loading…';

        try {
            const page = await api('/products?' + params.toString(), { auth: false });
            const meta = page.page || page;            // works with both Page JSON shapes
            const items = page.content || [];
            state.totalPages = meta.totalPages || 0;

            items.forEach((p) => state.products.set(p.id, p));

            if (items.length === 0) {
                grid.replaceChildren(stateBox({
                    icon: '🔍',
                    title: 'No products found',
                    text: filtered
                        ? 'Nothing matches these filters. Try a different search or clear the filters.'
                        : 'There are no products in the shop yet. Check back soon.',
                    actions: filtered
                        ? [el('button', { type: 'button', class: 'secondary', onclick: resetFilters }, 'Clear filters')]
                        : [],
                }));
            } else {
                grid.replaceChildren(...items.map(productCard));
            }
            const total = meta.totalElements ?? items.length;
            $('result-info').textContent = `${total} ${total === 1 ? 'product' : 'products'}`;
            $('page-info').textContent = state.totalPages > 0
                ? `Page ${state.page + 1} of ${state.totalPages}`
                : '';
            document.querySelector('.pager').hidden = state.totalPages <= 1;
            $('prev-page').disabled = state.page <= 0;
            $('next-page').disabled = state.page + 1 >= state.totalPages;
        } catch (error) {
            grid.replaceChildren(errorText(error.message, loadProducts));
            $('result-info').textContent = '';
            document.querySelector('.pager').hidden = true;
            $('prev-page').disabled = true;
            $('next-page').disabled = true;
            if (error.status !== 0) handleError(error);
        }
    }

    function productCard(p) {
        const open = () => openProduct(p.id);
        return el('article', { class: 'card' },
            el('button', { type: 'button', class: `media ${mediaClass(p.category)}`, onclick: open, title: p.name },
                el('span', { class: 'media-emoji' }, icon(p.category)),
                stockBadge(p.stock)),
            el('div', { class: 'card-body' },
                el('span', { class: 'card-kicker' }, label(p.category)),
                el('h3', {}, el('button', { type: 'button', class: 'card-title', onclick: open }, p.name)),
                el('p', { class: 'vendor' }, p.vendorShopName ? `by ${p.vendorShopName}` : ''),
                el('div', { class: 'card-foot' },
                    priceEl(p.price, p.currency),
                    el('button', {
                        type: 'button', disabled: p.stock < 1,
                        onclick: (event) => addToCart(p, 1, event.currentTarget),
                    }, p.stock < 1 ? 'Sold out' : '+ Add'))));
    }

    async function openProduct(id) {
        showView('product');
        const view = $('view-product');
        const back = el('button', { type: 'button', class: 'link back', onclick: () => showView('shop') }, '← Back to products');
        view.replaceChildren(back, loading('Loading product…'));

        try {
            const p = await api('/products/' + encodeURIComponent(id), { auth: false });
            state.products.set(p.id, p);
            const field = CATEGORY_FIELD[p.category];
            const qty = stepper(1, p.stock, null, p.stock < 1);
            const priceHolder = el('div', {}, priceEl(p.price, p.currency));

            const specs = [['Category', label(p.category)], ['Vendor', p.vendorShopName || 'Unknown shop']];
            if (field && p[field[0]] !== null && p[field[0]] !== undefined) specs.push([field[1], String(p[field[0]])]);
            specs.push(['In stock', String(p.stock)]);

            view.replaceChildren(back, el('article', { class: 'detail' },
                el('div', { class: `detail-media ${mediaClass(p.category)}` },
                    el('span', { class: 'media-emoji' }, icon(p.category))),
                el('div', { class: 'detail-info' },
                    categoryTag(p.category),
                    el('h1', {}, p.name),
                    el('p', { class: 'vendor' }, 'Sold by ', el('b', {}, p.vendorShopName || 'unknown shop')),
                    el('div', { class: 'detail-price' }, priceHolder, stockBadge(p.stock)),
                    currencySwitch(p.id, priceHolder),
                    p.description ? el('p', { class: 'description' }, p.description) : null,
                    el('dl', { class: 'spec' }, specs.map(([k, v]) => el('div', {}, el('dt', {}, k), el('dd', {}, v)))),
                    el('div', { class: 'buy-row' },
                        qty,
                        el('button', {
                            type: 'button', disabled: p.stock < 1,
                            onclick: (event) => addToCart(p, parseInt(qty.input.value, 10) || 1, event.currentTarget),
                        }, p.stock < 1 ? 'Out of stock' : 'Add to cart')),
                    el('p', { class: 'fine' }, 'Category fees and 5% VAT are added on the invoice.'))));
        } catch (error) {
            view.replaceChildren(back, error.status === 404
                ? stateBox({
                    icon: '📦', title: 'Product not found', text: 'This product no longer exists.',
                    actions: [el('button', { type: 'button', class: 'secondary', onclick: () => showView('shop') }, 'Browse products')],
                })
                : errorText(error.message, () => openProduct(id)));
        }
    }

    // ---------- cart ----------

    function updateCartCount() {
        let count = 0;
        state.cart.forEach((line) => { count += line.quantity; });
        const pill = $('cart-count');
        const changed = pill.textContent !== String(count);
        pill.textContent = String(count);
        pill.classList.toggle('has-items', count > 0);
        if (changed && count > 0) {
            pill.classList.remove('bump');
            void pill.offsetWidth;                 // restart the animation
            pill.classList.add('bump');
        }
    }

    function addToCart(product, quantity, button) {
        const current = state.cart.get(product.id);
        let wanted = (current ? current.quantity : 0) + quantity;
        if (wanted > product.stock) {
            wanted = product.stock;
            notify(`Only ${product.stock} of "${product.name}" in stock.`, 'error');
        } else {
            notify(`Added "${product.name}" to your cart.`, 'success');
            flashDone(button);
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
        const line = state.cart.get(productId);
        state.cart.delete(productId);
        updateCartCount();
        renderCart();
        if (line) notify(`Removed "${line.product.name}" from your cart.`, 'info');
    }

    function renderCart() {
        const view = $('view-cart');
        if (state.cart.size === 0) {
            view.replaceChildren(
                el('div', { class: 'page-title' }, el('h1', {}, 'Your cart')),
                stateBox({
                    icon: '🛍️',
                    title: 'Your cart is empty',
                    text: 'Browse the shop and add something you like.',
                    actions: [el('button', { type: 'button', onclick: () => showView('shop') }, 'Start shopping')],
                }));
            return;
        }

        let subtotal = 0;
        let count = 0;
        const items = [...state.cart.entries()].map(([id, line]) => {
            const lineTotal = Number(line.product.price) * line.quantity;
            subtotal += lineTotal;
            count += line.quantity;
            return el('div', { class: 'cart-item' },
                thumb(line.product),
                el('div', {},
                    el('p', { class: 'name' }, line.product.name),
                    el('p', { class: 'unit' }, `${money(line.product.price)} each`),
                    el('button', { type: 'button', class: 'link remove', onclick: () => removeFromCart(id) }, 'Remove')),
                stepper(line.quantity, line.product.stock, (q) => setQuantity(id, q)),
                el('span', { class: 'line-total' }, money(lineTotal)));
        });

        const canOrder = state.user && state.user.role === 'CUSTOMER';
        const placeButton = el('button', {
            type: 'button', id: 'place-order',
            disabled: !canOrder || state.placingOrder,
            onclick: (event) => placeOrder(event.currentTarget),
        }, state.placingOrder ? [spinner(), 'Placing order…'] : 'Place order');

        let hint = null;
        if (!state.user) hint = el('p', { class: 'hint' }, 'Sign in with a customer account to place your order.');
        else if (!canOrder) hint = el('p', { class: 'hint' }, 'Only customer accounts can place orders.');

        view.replaceChildren(
            el('div', { class: 'page-title' },
                el('h1', {}, 'Your cart'),
                el('span', {}, `${count} ${count === 1 ? 'item' : 'items'}`)),
            el('div', { class: 'cart-layout' },
                el('div', { class: 'cart-items' }, items),
                el('div', { class: 'summary' },
                    el('h2', {}, 'Order summary'),
                    el('div', { class: 'summary-row' }, el('span', {}, `Items (${count})`), el('span', {}, money(subtotal))),
                    el('div', { class: 'summary-row' }, el('span', {}, 'Fees and VAT'), el('span', {}, 'On invoice')),
                    el('div', { class: 'summary-row total' }, el('span', {}, 'Subtotal'), el('span', {}, money(subtotal))),
                    hint,
                    !state.user
                        ? el('button', { type: 'button', class: 'btn-dark', onclick: (e) => { e.stopPropagation(); window.scrollTo({ top: 0 }); toggleSignIn(true); } }, 'Sign in to order')
                        : null,
                    state.user ? placeButton : null,
                    el('button', { type: 'button', class: 'ghost', onclick: () => showView('shop') }, 'Continue shopping'))));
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
        button.replaceChildren(spinner(), 'Placing order…');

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
            list.replaceChildren(stateBox({ icon: '🔒', title: 'Sign in to see your orders', text: 'Use the Sign in button at the top of the page.' }));
            return;
        }
        const heading = { VENDOR: 'Orders for your shop', ADMIN: 'All orders' }[state.user.role] || 'My orders';
        const title = (extra) => el('div', { class: 'page-title' }, el('h1', {}, heading), extra || null);
        list.replaceChildren(title(), loading('Loading your orders…'));

        try {
            const orders = await api('/orders');
            await ensureProductNames(orders.flatMap((o) => o.items.map((i) => i.productId)));
            if (orders.length === 0) {
                list.replaceChildren(title(), stateBox({
                    icon: '🧾', title: 'No orders yet', text: 'When you place an order, it and its invoice will appear here.',
                    actions: [el('button', { type: 'button', onclick: () => showView('shop') }, 'Start shopping')],
                }));
                return;
            }
            const sorted = [...orders].sort((a, b) => new Date(b.placedAt || 0) - new Date(a.placedAt || 0));
            list.replaceChildren(
                title(el('span', {}, `${orders.length} ${orders.length === 1 ? 'order' : 'orders'}`)),
                ...sorted.map(orderCard));
        } catch (error) {
            list.replaceChildren(title(), errorText(error.message, loadOrders));
            handleError(error);
        }
    }

    function orderCard(order) {
        let total = 0;
        const lines = order.items.map((item) => {
            total += Number(item.lineTotal);
            const product = state.products.get(item.productId);
            return el('li', { class: 'order-line' },
                thumb(product),
                el('div', {},
                    el('div', { class: 'name' }, product ? product.name : item.productId),
                    el('div', { class: 'qty' }, `${item.quantity} × ${money(item.unitPrice)}`)),
                el('span', { class: 'amt' }, money(item.lineTotal)));
        });

        const status = String(order.status);
        const meta = (name, value, cls) => el('div', {}, el('small', {}, name), el('span', { class: cls }, value));
        return el('article', { class: 'order-card' },
            el('div', { class: 'order-head' },
                el('div', { class: 'order-meta' },
                    meta('Order', `#${order.id.slice(0, 8)}`, 'order-id'),
                    meta('Placed', shortDate(order.placedAt)),
                    meta('Items total', money(total))),
                el('span', { class: `badge status-${status.toLowerCase()}` }, label(status))),
            el('ul', { class: 'order-lines' }, lines),
            el('div', { class: 'order-foot' },
                el('span', { class: 'muted' }, formatDate(order.placedAt)),
                el('div', { class: 'actions' },
                    orderStatusControl(order),
                    el('button', { type: 'button', class: 'ghost small', onclick: () => openOrderDetail(order.id) }, 'Details'),
                    order.invoiceId
                        ? el('button', { type: 'button', class: 'secondary small', onclick: () => openInvoice(order.invoiceId) }, '🧾 View invoice')
                        : (hasRole('VENDOR') ? null : el('span', { class: 'muted' }, 'No invoice')))));
    }

    async function openInvoice(invoiceId) {
        const panel = $('invoice-panel');
        panel.hidden = false;
        panel.replaceChildren(loading('Loading invoice…'));

        try {
            const invoice = await api('/invoices/' + encodeURIComponent(invoiceId));
            const row = (name, value, cls) => [el('dt', { class: cls }, name), el('dd', { class: cls }, value)];
            panel.replaceChildren(
                el('div', { class: 'invoice-top' },
                    el('div', {},
                        el('span', { class: 'invoice-tag' }, 'Invoice'),
                        el('h2', {}, invoice.invoiceNumber),
                        el('p', { class: 'muted' }, `Issued ${formatDate(invoice.issuedAt)}`)),
                    el('div', { class: 'invoice-amount' },
                        el('small', {}, 'Amount due'),
                        priceEl(invoice.total))),
                el('dl', { class: 'invoice' },
                    row('Subtotal', money(invoice.subtotal)),
                    row('Category fees', money(invoice.fees)),
                    row('VAT (5%)', money(invoice.vat)),
                    row('Total', money(invoice.total), 'grand')),
                el('div', { class: 'actions' },
                    el('button', { type: 'button', onclick: (event) => downloadInvoice(invoice, event.currentTarget) }, 'Download .txt'),
                    el('button', { type: 'button', class: 'ghost', onclick: closeInvoice }, 'Close')));
            panel.scrollIntoView({ behavior: 'smooth', block: 'start' });
        } catch (error) {
            panel.replaceChildren(errorText(error.message, () => openInvoice(invoiceId)));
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
        setBusy(button, true, 'Downloading…');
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
            notify(`Downloaded ${name}.`, 'success');
        } catch (error) {
            handleError(error);
        } finally {
            setBusy(button, false);
        }
    }

    // ---------- shared building blocks for the role screens ----------

    const ROLE_VIEWS = { sell: ['VENDOR', 'ADMIN'], inventory: ['STAFF', 'ADMIN'], admin: ['ADMIN'], account: null };
    const SIZES = ['XS', 'S', 'M', 'L', 'XL', 'XXL'];
    const CURRENCIES = ['OMR', 'USD', 'EUR', 'GBP', 'AED', 'SAR', 'INR'];

    const hasRole = (...roles) => Boolean(state.user && roles.includes(state.user.role));

    function panel({ icon: ic = '•', title, sub, endpoint, span }, ...children) {
        return el('section', { class: `panel-card ${span || ''}` },
            el('div', { class: 'panel-head' },
                el('div', {},
                    el('h2', {}, el('span', { class: 'panel-icon' }, ic), title),
                    sub ? el('p', {}, sub) : null),
                endpoint ? el('span', { class: 'endpoint' }, endpoint) : null),
            children);
    }

    function dashHero(eyebrow, title, text) {
        return el('div', { class: 'dash-hero' },
            el('div', { class: 'hero-glow' }),
            el('span', { class: 'eyebrow' }, eyebrow),
            el('h1', {}, title),
            el('p', {}, text));
    }

    const field = (labelText, control, cls = '') => el('label', { class: `field ${cls}` }, el('span', {}, labelText), control);

    function selectEl(options, value, attrs = {}) {
        const node = el('select', attrs, options.map(([v, text]) => el('option', { value: v }, text)));
        if (value !== undefined && value !== null) node.value = value;
        return node;
    }

    function resultBox(kind, ...children) {
        return el('div', { class: `result ${kind}` }, children);
    }

    function kv(pairs) {
        return el('dl', { class: 'kv' }, pairs.filter(Boolean).map(([k, v]) => [el('dt', {}, k), el('dd', {}, v)]));
    }

    // A button that needs a second press to run, so a slip of the mouse can't delete anything.
    function confirmButton(text, confirmText, onConfirm, cls = 'danger-soft small') {
        let armed = false;
        let timer = null;
        const button = el('button', { type: 'button', class: cls }, text);
        button.addEventListener('click', async (event) => {
            event.stopPropagation();
            if (!armed) {
                armed = true;
                button.classList.add('confirming');
                button.textContent = confirmText;
                timer = setTimeout(() => { armed = false; button.classList.remove('confirming'); button.textContent = text; }, 3500);
                return;
            }
            clearTimeout(timer);
            armed = false;
            button.classList.remove('confirming');
            button.textContent = text;
            await onConfirm(button);
        });
        return button;
    }

    // Runs an API call from a form button: spinner while busy, toast on failure.
    async function run(button, busyText, task) {
        setBusy(button, true, busyText);
        try {
            return await task();
        } catch (error) {
            handleError(error);
            return undefined;
        } finally {
            setBusy(button, false);
        }
    }

    function copyChip(value) {
        return el('span', { class: 'id-chip' }, value,
            el('button', {
                type: 'button', class: 'secondary',
                onclick: async (event) => {
                    try { await navigator.clipboard.writeText(value); flashDone(event.currentTarget, 'Copied'); }
                    catch (ignored) { notify('Copy failed. Select the ID and copy it by hand.', 'error'); }
                },
            }, 'Copy'));
    }

    function productCell(p) {
        return el('div', { class: 'prod-cell' }, thumb(p),
            el('div', {}, el('b', {}, p ? p.name : 'Unknown product'), p && p.vendorShopName ? el('small', {}, p.vendorShopName) : null));
    }

    // Whole catalog (all pages), for pickers and the seller list.
    async function loadCatalog(force = false) {
        if (state.catalog && !force) return state.catalog;
        const all = [];
        for (let page = 0; page < 50; page += 1) {
            const data = await api(`/products?page=${page}&size=100&sort=name,asc`, { auth: false });
            const items = data.content || [];
            all.push(...items);
            const meta = data.page || data;
            if (page + 1 >= (meta.totalPages || 0)) break;
        }
        all.forEach((p) => state.products.set(p.id, p));
        state.catalog = all;
        return all;
    }

    function shopsFrom(catalog) {
        const shops = new Map();
        catalog.forEach((p) => { if (p.vendorId) shops.set(p.vendorId, p.vendorShopName || p.vendorId); });
        return [...shops.entries()].sort((a, b) => String(a[1]).localeCompare(String(b[1])));
    }

    const productOptions = (catalog) => [['', 'Choose a product…'],
        ...catalog.map((p) => [p.id, `${p.name} · ${p.vendorShopName || ''} (${p.stock} in stock)`])];

    // ---------- account ----------

    function setAuthMode(mode) {
        for (const b of document.querySelectorAll('#auth-mode .seg-btn')) b.classList.toggle('active', b.dataset.mode === mode);
        $('signin-form').hidden = mode !== 'signin';
        $('register-form').hidden = mode !== 'register';
    }

    function regRole() {
        const active = document.querySelector('#reg-role .seg-btn.active');
        return active ? active.dataset.role : 'CUSTOMER';
    }

    async function onRegister(event) {
        event.preventDefault();
        const button = event.currentTarget.querySelector('button[type="submit"]');
        const role = regRole();
        const body = {
            fullName: $('reg-name').value.trim(),
            email: $('reg-email').value.trim(),
            password: $('reg-password').value,
            role,
            shopName: role === 'VENDOR' ? $('reg-shop').value.trim() : null,
        };
        if (role === 'VENDOR' && !body.shopName) { notify('Enter a shop name for your vendor account.', 'error'); return; }
        const created = await run(button, 'Creating…', () => api('/auth/register', { method: 'POST', body, auth: false }));
        if (!created) return;
        $('register-form').reset();
        notify(role === 'VENDOR'
            ? `Account created. Your shop "${body.shopName}" is waiting for admin approval.`
            : 'Account created. Welcome to RedStack Bazaar!', 'success');
        await signIn(body.email, body.password, null);
        setAuthMode('signin');
    }

    async function renderAccountView() {
        const view = $('view-account');
        if (!state.user) { view.replaceChildren(stateBox({ icon: '🔒', title: 'Sign in to see your account' })); return; }
        if (state.user.role === 'VENDOR') await resolveMyShop();
        const u = state.user;
        const shopResult = el('div');
        const shopName = el('input', { type: 'text', maxlength: '100', placeholder: 'e.g. Muscat Fashion', required: true });
        const shopForm = el('form', {
            onsubmit: async (event) => {
                event.preventDefault();
                const button = event.currentTarget.querySelector('button[type="submit"]');
                const shop = await run(button, 'Creating…', () => api('/vendors', { method: 'POST', body: { shopName: shopName.value.trim() } }));
                if (!shop) return;
                state.myShop = shop;
                notify(`Shop "${shop.shopName}" created. An admin needs to approve it.`, 'success');
                shopResult.replaceChildren(resultBox('ok', kv([
                    ['Shop', shop.shopName], ['Status', label(shop.status)], ['Shop ID', copyChip(shop.id)]]),
                el('p', { class: 'fine' }, 'Send the shop ID to an admin so they can approve it.')));
            },
        }, field('Shop name', shopName), el('div', { class: 'form-actions' }, el('button', { type: 'submit' }, 'Create shop')));

        view.replaceChildren(
            dashHero('My account', u.fullName || u.email, `${label(u.role)} account · ${u.email}`),
            el('div', { class: 'dash-grid' },
                panel({ icon: '👤', title: 'Profile', endpoint: 'GET /api/me' },
                    kv([['Name', u.fullName || '—'], ['Email', u.email], ['Role', label(u.role)],
                        ['Sign-in', label(u.provider || 'LOCAL')], ['Active', u.enabled === false ? 'No' : 'Yes'],
                        ['Member since', shortDate(u.createdAt)], ['Account ID', copyChip(u.id)]]),
                    el('p', { class: 'fine' }, 'An admin needs your account ID to change your role.')),
                u.role === 'VENDOR'
                    ? panel(state.myShop
                        ? { icon: '🏪', title: 'My shop', sub: 'Your products are managed on the Sell tab.', endpoint: 'GET /api/vendors/me' }
                        : { icon: '🏪', title: 'Open a shop', sub: 'Vendors who signed up without a shop, or were made vendors by an admin, can create one here.', endpoint: 'POST /api/vendors' },
                        state.myShop ? resultBox('ok', kv([['Shop', state.myShop.shopName], ['Status', label(state.myShop.status)], ['Shop ID', copyChip(state.myShop.id)]])) : shopForm,
                        shopResult)
                    : panel({ icon: '🧭', title: 'What you can do' },
                        el('ul', { class: 'fine' },
                            hasRole('CUSTOMER') ? el('li', {}, 'Shop, place orders and download invoices.') : null,
                            hasRole('STAFF') ? el('li', {}, 'Receive stock with the scanner and update order status in Inventory.') : null,
                            hasRole('ADMIN') ? el('li', {}, 'Everything: products, orders, stock, reports, roles and vendor approval.') : null))));
    }

    // ---------- product currency (F7) ----------

    function currencySwitch(productId, priceHolder) {
        const select = selectEl(CURRENCIES.map((c) => [c, c]), 'OMR');
        select.addEventListener('change', async () => {
            const wanted = select.value;
            try {
                const p = await api(`/products/${encodeURIComponent(productId)}?currency=${encodeURIComponent(wanted)}`, { auth: false });
                priceHolder.replaceChildren(priceEl(p.price, p.currency));
                if (p.currency !== wanted) notify(`Live rates are unavailable right now, so the price is shown in ${p.currency}.`, 'info');
            } catch (error) {
                select.value = 'OMR';
                handleError(error);
            }
        });
        return el('label', { class: 'currency-switch' }, 'Show price in', select);
    }

    // ---------- order details and admin status ----------

    const STATUS_FLOW = { PLACED: ['PAID', 'CANCELLED'], PAID: ['SHIPPED', 'CANCELLED'], SHIPPED: ['DELIVERED'], DELIVERED: [], CANCELLED: [] };

    async function openOrderDetail(orderId) {
        const box = $('order-detail');
        box.hidden = false;
        box.replaceChildren(loading('Loading order…'));
        box.scrollIntoView({ behavior: 'smooth', block: 'start' });
        try {
            const [order, items] = await Promise.all([
                api('/orders/' + encodeURIComponent(orderId)),
                api(`/orders/${encodeURIComponent(orderId)}/items`),
            ]);
            await ensureProductNames(items.map((i) => i.productId));
            let total = 0;
            const rows = items.map((item) => {
                total += Number(item.lineTotal);
                return el('tr', {},
                    el('td', {}, productCell(state.products.get(item.productId))),
                    el('td', { class: 'num' }, String(item.quantity)),
                    el('td', { class: 'num' }, money(item.unitPrice)),
                    el('td', { class: 'num' }, money(item.lineTotal)));
            });
            box.replaceChildren(
                el('div', { class: 'invoice-top' },
                    el('div', {},
                        el('span', { class: 'invoice-tag' }, 'Order details'),
                        el('h2', { class: 'order-id' }, `#${order.id.slice(0, 8)}`),
                        el('p', { class: 'muted' }, `Placed ${formatDate(order.placedAt)}`)),
                    el('div', { class: 'invoice-amount' },
                        el('small', {}, 'Status'),
                        el('span', { class: `badge status-${String(order.status).toLowerCase()}` }, label(order.status)))),
                kv([['Order ID', copyChip(order.id)], ['Lines', `${items.length}`], ['Items total', money(total)]]),
                el('div', { class: 'table-scroll' }, el('table', { class: 'data' },
                    el('thead', {}, el('tr', {}, el('th', {}, 'Product'), el('th', { class: 'num' }, 'Qty'), el('th', { class: 'num' }, 'Unit price'), el('th', { class: 'num' }, 'Line total'))),
                    el('tbody', {}, rows))),
                el('div', { class: 'actions' },
                    order.invoiceId ? el('button', { type: 'button', class: 'secondary small', onclick: () => openInvoice(order.invoiceId) }, '🧾 Invoice') : null,
                    el('button', { type: 'button', class: 'ghost small', onclick: () => { box.hidden = true; box.replaceChildren(); } }, 'Close')),
                el('p', { class: 'fine' }, el('span', { class: 'endpoint' }, 'GET /api/orders/{id}'), ' ', el('span', { class: 'endpoint' }, 'GET /api/orders/{id}/items')));
        } catch (error) {
            box.replaceChildren(errorText(error.message, () => openOrderDetail(orderId)));
            handleError(error);
        }
    }

    async function changeOrderStatus(orderId, status, button) {
        return run(button, 'Saving…', async () => {
            const updated = await api(`/orders/${encodeURIComponent(orderId)}/status`, { method: 'PATCH', body: { status } });
            notify(`Order #${String(orderId).slice(0, 8)} is now ${label(updated.status)}.`, 'success');
            return updated;
        });
    }

    function orderStatusControl(order) {
        const next = STATUS_FLOW[order.status] || [];
        if (!hasRole('ADMIN', 'STAFF') || next.length === 0) return null;
        const select = selectEl(next.map((s) => [s, label(s)]));
        return el('div', { class: 'order-admin' }, select,
            el('button', {
                type: 'button', class: 'secondary small',
                onclick: async (event) => { if (await changeOrderStatus(order.id, select.value, event.currentTarget)) loadOrders(); },
            }, 'Update status'));
    }

    // ---------- sell: products for vendors and admins ----------

    function productForm(existing, onSaved) {
        const p = existing || {};
        const name = el('input', { type: 'text', required: true, maxlength: '255', value: p.name || '' });
        const description = el('textarea', { maxlength: '1000' }, p.description || '');
        const price = el('input', { type: 'number', required: true, min: '0.001', step: '0.001', value: p.price ?? '' });
        const stock = el('input', { type: 'number', required: true, min: '0', step: '1', value: p.stock ?? 0 });
        const category = selectEl([['CLOTHES', '👕 Clothes'], ['ELECTRONICS', '🎧 Electronics'], ['FURNITURE', '🪑 Furniture'], ['TOYS', '🧸 Toys']], p.category || 'CLOTHES');
        const size = selectEl(SIZES.map((s) => [s, s]), p.size || 'M');
        const warranty = el('input', { type: 'number', min: '1', step: '1', value: p.warrantyMonths ?? 12 });
        const material = el('input', { type: 'text', maxlength: '255', value: p.material || '', placeholder: 'e.g. Oak' });
        const minAge = el('input', { type: 'number', min: '0', max: '18', step: '1', value: p.minAge ?? 3 });
        const extra = {
            CLOTHES: field('Size', size), ELECTRONICS: field('Warranty (months)', warranty),
            FURNITURE: field('Material', material), TOYS: field('Minimum age', minAge),
        };
        const extraHolder = el('div');
        const showExtra = () => extraHolder.replaceChildren(extra[category.value]);
        category.addEventListener('change', showExtra);
        showExtra();

        let shopSelect = null;
        if (!existing && hasRole('ADMIN')) {
            const shops = shopsFrom(state.catalog || []);
            shopSelect = el('input', { type: 'text', list: 'shop-ids', placeholder: 'Shop ID (approved shop)', required: true, class: 'mono' });
            const list = el('datalist', { id: 'shop-ids' }, shops.map(([id, n]) => el('option', { value: id }, n)));
            shopSelect = el('div', {}, shopSelect, list);
        }

        const form = el('form', { class: 'form-grid' },
            field('Product name', name, 'full'),
            field('Description', description, 'full'),
            field('Price (OMR)', price),
            field('Stock', stock),
            field('Category', category),
            extraHolder,
            shopSelect ? field('Owner shop (admin only)', shopSelect, 'full') : null,
            el('div', { class: 'form-actions full' },
                el('button', { type: 'submit' }, existing ? 'Save changes' : 'Add product'),
                existing ? el('button', { type: 'button', class: 'ghost', onclick: () => onSaved(null) }, 'Cancel') : null));

        form.addEventListener('submit', async (event) => {
            event.preventDefault();
            const c = category.value;
            const body = {
                name: name.value.trim(), description: description.value.trim() || null,
                price: Number(price.value), stock: parseInt(stock.value, 10) || 0, category: c,
                size: c === 'CLOTHES' ? size.value : null,
                warrantyMonths: c === 'ELECTRONICS' ? parseInt(warranty.value, 10) : null,
                material: c === 'FURNITURE' ? material.value.trim() : null,
                minAge: c === 'TOYS' ? parseInt(minAge.value, 10) : null,
            };
            const button = form.querySelector('button[type="submit"]');
            const saved = await run(button, 'Saving…', () => (existing
                ? api('/products/' + encodeURIComponent(existing.id), { method: 'PUT', body })
                : api('/products' + (shopSelect ? `?vendorId=${encodeURIComponent(shopSelect.querySelector('input').value.trim())}` : ''), { method: 'POST', body })));
            if (!saved) return;
            notify(existing ? `Saved "${saved.name}".` : `Added "${saved.name}" to the shop.`, 'success');
            if (!existing) form.reset();
            onSaved(saved);
        });
        return form;
    }

    // The signed-in vendor's own shop, from GET /api/vendors/me (or the shop they just created).
    async function resolveMyShop() {
        if (state.myShop) return state.myShop;
        try {
            state.myShop = await api('/vendors/me');
        } catch (error) {
            if (error.status !== 404) handleError(error);
            state.myShop = null;
        }
        return state.myShop;
    }

    async function renderSell() {
        const view = $('view-sell');
        if (!hasRole('VENDOR', 'ADMIN')) { view.replaceChildren(stateBox({ icon: '🔒', title: 'Vendors and admins only' })); return; }
        view.replaceChildren(
            dashHero(hasRole('ADMIN') ? 'Admin · Products' : 'Vendor studio', 'Sell on the bazaar',
                hasRole('ADMIN') ? 'Add products to any approved shop, and edit or remove any listing.'
                    : 'Add products to your approved shop and keep your listings up to date.'),
            loading('Loading products…'));
        let catalog;
        try { catalog = await loadCatalog(true); } catch (error) { view.lastChild.replaceWith(errorText(error.message, renderSell)); return; }

        const isVendor = hasRole('VENDOR');
        // A vendor only ever sees their own shop. Admins can browse every shop.
        const myShop = isVendor ? await resolveMyShop() : null;
        const ownShopId = myShop ? myShop.id : null;

        const editHolder = el('div');
        const listHolder = el('div');
        const shopFilter = selectEl([['', 'All shops'], ...shopsFrom(catalog)], state.sellShop || '');
        shopFilter.addEventListener('change', () => { state.sellShop = shopFilter.value; drawList(); });
        const visible = () => (isVendor
            ? catalog.filter((p) => ownShopId && p.vendorId === ownShopId)
            : catalog.filter((p) => !state.sellShop || p.vendorId === state.sellShop));

        const refresh = async () => { catalog = await loadCatalog(true); drawList(); };

        const startEdit = (p) => {
            editHolder.replaceChildren(panel({ icon: '✏️', title: `Edit "${p.name}"`, endpoint: 'PUT /api/products/{id}', span: 'span-all' },
                productForm(p, async (saved) => { editHolder.replaceChildren(); if (saved) await refresh(); })));
            editHolder.scrollIntoView({ behavior: 'smooth', block: 'start' });
        };

        function drawList() {
            const rows = visible().map((p) => el('tr', {},
                el('td', {}, productCell(p)),
                el('td', {}, label(p.category)),
                el('td', { class: 'num' }, money(p.price)),
                el('td', { class: 'num' }, String(p.stock)),
                el('td', {}, el('div', { class: 'row-actions' },
                    el('button', { type: 'button', class: 'secondary small', onclick: () => startEdit(p) }, 'Edit'),
                    confirmButton('Delete', 'Sure?', async (button) => {
                        const ok = await run(button, '…', async () => { await api('/products/' + encodeURIComponent(p.id), { method: 'DELETE' }); return true; });
                        if (ok) { notify(`Deleted "${p.name}".`, 'info'); state.products.delete(p.id); await refresh(); }
                    })))));
            listHolder.replaceChildren(rows.length
                ? el('div', { class: 'table-scroll' }, el('table', { class: 'data' },
                    el('thead', {}, el('tr', {}, el('th', {}, 'Product'), el('th', {}, 'Category'), el('th', { class: 'num' }, 'Price'), el('th', { class: 'num' }, 'Stock'), el('th', {}, ''))),
                    el('tbody', {}, rows)))
                : el('p', { class: 'empty-mini' }, isVendor && !ownShopId
                    ? 'We could not find an approved shop for your account yet. Once an admin approves your shop, your products appear here.'
                    : 'No products in this shop yet. Add your first one above.'));
        }
        drawList();

        view.replaceChildren(view.firstChild,
            el('div', { class: 'dash-grid' },
                panel({ icon: '➕', title: 'Add a product', sub: hasRole('ADMIN') ? 'Pick the approved shop that will own it.' : 'It is listed under your approved shop.', endpoint: 'POST /api/products' },
                    productForm(null, () => refresh())),
                panel({ icon: '💡', title: 'Tips' },
                    el('ul', { class: 'fine' },
                        el('li', {}, 'Clothes need a size, electronics a warranty, furniture a material and toys a minimum age.'),
                        el('li', {}, 'Electronics add a 2% warranty fee and furniture 5 OMR delivery per line on the invoice.'),
                        hasRole('VENDOR') ? el('li', {}, 'Your shop must be approved by an admin before you can add or edit products. You can only change your own listings.') : null,
                        hasRole('ADMIN') ? el('li', {}, 'Use the shop filter to find a shop\u2019s listings.') : null)),
                el('div', { class: 'span-all' }, editHolder),
                panel({
                    icon: '📦',
                    title: isVendor ? (myShop ? `My products · ${myShop.shopName}` : 'My products') : 'Listings',
                    sub: isVendor
                        ? (myShop ? `Shop status: ${label(myShop.status)}` : 'Only your own shop\u2019s products are shown here.')
                        : `${catalog.length} products in the catalog`,
                    endpoint: 'PUT · DELETE /api/products/{id}', span: 'span-all',
                },
                isVendor ? null : el('div', { class: 'form-actions' }, field('Shop', shopFilter)),
                listHolder)));
    }

    // ---------- scanner (public decoder) ----------

    function boxesView(boxes) {
        const total = boxes.reduce((a, b) => a + b, 0);
        return [el('div', { class: 'boxes' }, boxes.length ? boxes.map((b) => el('span', { class: 'box-chip' }, String(b))) : el('span', { class: 'muted' }, 'No boxes')),
            el('p', { class: 'muted' }, `${boxes.length} ${boxes.length === 1 ? 'box' : 'boxes'} · `, el('b', {}, `${total} units`))];
    }

    async function renderScanner() {
        const view = $('view-scanner');
        const out = el('div');
        const seq = el('input', { type: 'text', placeholder: 'e.g. aa or dbcdzzc', class: 'mono', required: true, pattern: '[a-z_]+' });
        const quick = el('form', {
            onsubmit: async (event) => {
                event.preventDefault();
                const button = event.currentTarget.querySelector('button[type="submit"]');
                const boxes = await run(button, 'Decoding…', () => api(`/scanner/decode?input=${encodeURIComponent(seq.value.trim())}`, { auth: false }));
                if (boxes) out.replaceChildren(resultBox('ok', el('b', {}, 'Decoded'), boxesView(boxes)));
            },
        }, field('Barcode sequence', seq), el('div', { class: 'form-actions' }, el('button', { type: 'submit' }, 'Decode')), out);

        const out2 = el('div');
        const seq2 = el('input', { type: 'text', placeholder: 'Sequence', class: 'mono', required: true });
        const prod2 = selectEl([['', 'Loading products…']]);
        const scanForm = el('form', {
            onsubmit: async (event) => {
                event.preventDefault();
                if (!state.user) { notify('Sign in to use the scan decoder.', 'error'); return; }
                if (!prod2.value) { notify('Choose a product.', 'error'); return; }
                const button = event.currentTarget.querySelector('button[type="submit"]');
                const r = await run(button, 'Decoding…', () => api('/scanner/decode', { method: 'POST', body: { productId: prod2.value, sequence: seq2.value.trim() } }));
                if (r) out2.replaceChildren(resultBox('ok', kv([['Scan ID', copyChip(r.scanId)]]), boxesView(r.boxes || []),
                    el('p', { class: 'fine' }, 'This is a dry run: stock is not changed. Use Inventory to receive a delivery.')));
            },
        }, el('div', { class: 'form-grid' }, field('Product', prod2, 'full'), field('Sequence', seq2, 'full')),
        el('div', { class: 'form-actions' }, el('button', { type: 'submit', class: 'btn-dark' }, state.user ? 'Decode scan' : 'Sign in to use')), out2);

        view.replaceChildren(
            dashHero('Barcode scanner', 'Decode a delivery', 'Each sequence encodes boxes: the first reading says how many readings follow. a=1 … y=25, z adds 26 and continues, _ is 0.'),
            el('div', { class: 'dash-grid' },
                panel({ icon: '🔎', title: 'Quick decode', sub: 'Public. Lowercase letters and underscores only.', endpoint: 'GET /api/scanner/decode' }, quick),
                panel({ icon: '🧪', title: 'Decode as a scan', sub: 'Signed-in users. Checks a sequence against a product without changing stock.', endpoint: 'POST /api/scanner/decode' }, scanForm)));
        try {
            const catalog = await loadCatalog();
            prod2.replaceChildren(...productOptions(catalog).map(([v, t]) => el('option', { value: v }, t)));
        } catch (error) { prod2.replaceChildren(el('option', { value: '' }, 'Could not load products')); }
    }

    // ---------- inventory: staff and admin ----------

    async function renderInventory() {
        const view = $('view-inventory');
        if (!hasRole('STAFF', 'ADMIN')) { view.replaceChildren(stateBox({ icon: '🔒', title: 'Staff and admins only' })); return; }
        view.replaceChildren(dashHero(hasRole('ADMIN') ? 'Admin · Inventory' : 'Staff desk', 'Inventory and fulfilment',
            'Receive deliveries with the barcode scanner, move orders along, and review every scan.'), loading('Loading…'));
        let catalog;
        try { catalog = await loadCatalog(true); } catch (error) { view.lastChild.replaceWith(errorText(error.message, renderInventory)); return; }

        // receive a delivery
        const prod = selectEl(productOptions(catalog));
        const seq = el('input', { type: 'text', class: 'mono', placeholder: 'e.g. dbcdzzc', required: true });
        const preview = el('div', { class: 'fine' });
        let previewTimer = null;
        seq.addEventListener('input', () => {
            clearTimeout(previewTimer);
            const value = seq.value.trim();
            if (!value) { preview.replaceChildren(); return; }
            previewTimer = setTimeout(async () => {
                try {
                    const boxes = await api(`/scanner/decode?input=${encodeURIComponent(value)}`, { auth: false });
                    const total = boxes.reduce((a, b) => a + b, 0);
                    preview.replaceChildren(`Preview: ${boxes.length} boxes, ${total} units`);
                } catch (error) { preview.replaceChildren(el('span', { class: 'error-text' }, error.message)); }
            }, 300);
        });
        const receiveOut = el('div');
        const receive = el('form', {
            onsubmit: async (event) => {
                event.preventDefault();
                if (!prod.value) { notify('Choose the product you are receiving.', 'error'); return; }
                const button = event.currentTarget.querySelector('button[type="submit"]');
                const r = await run(button, 'Receiving…', () => api('/inventory/scans', { method: 'POST', body: { productId: prod.value, sequence: seq.value.trim() } }));
                if (!r) return;
                notify(`Received ${r.unitsAdded} units. Stock is now ${r.stockNow}.`, 'success');
                receiveOut.replaceChildren(resultBox('ok', boxesView(r.boxes || []),
                    kv([['Units added', String(r.unitsAdded)], ['Stock now', String(r.stockNow)], ['Scanned by', r.scannedBy], ['Scan ID', copyChip(r.scanId)]])));
                seq.value = ''; preview.replaceChildren();
                drawHistory();
            },
        }, el('div', { class: 'form-grid' }, field('Product', prod, 'full'), field('Barcode sequence', seq, 'full')), preview,
        el('div', { class: 'form-actions' }, el('button', { type: 'submit' }, '📦 Receive delivery')), receiveOut);

        // order status by ID
        const orderId = el('input', { type: 'text', class: 'mono', placeholder: 'Order ID', required: true });
        const status = selectEl(['PAID', 'SHIPPED', 'DELIVERED', 'CANCELLED'].map((s) => [s, label(s)]));
        const statusOut = el('div');
        const statusForm = el('form', {
            onsubmit: async (event) => {
                event.preventDefault();
                const button = event.currentTarget.querySelector('button[type="submit"]');
                const updated = await changeOrderStatus(orderId.value.trim(), status.value, button);
                if (updated) statusOut.replaceChildren(resultBox('ok', kv([
                    ['Order', `#${updated.id.slice(0, 8)}`], ['Status', el('span', { class: `badge status-${updated.status.toLowerCase()}` }, label(updated.status))],
                    ['Lines', String(updated.items.length)]])));
            },
        }, el('div', { class: 'form-grid' }, field('Order ID', orderId, 'full'), field('New status', status, 'full')),
        el('p', { class: 'fine' }, 'Placed → Paid → Shipped → Delivered. Placed or paid orders can be cancelled, which puts the stock back.'),
        el('div', { class: 'form-actions' }, el('button', { type: 'submit', class: 'btn-dark' }, 'Update order')), statusOut);

        // scan history
        const historyHolder = el('div', {}, loading('Loading scans…'));
        const detailHolder = el('div');

        async function openScan(id) {
            detailHolder.replaceChildren(loading('Loading scan…'));
            try {
                const s = await api('/inventory/scans/' + encodeURIComponent(id));
                const fix = el('input', { type: 'text', class: 'mono', value: s.input, required: true });
                const correct = hasRole('ADMIN') ? el('form', {
                    onsubmit: async (event) => {
                        event.preventDefault();
                        const button = event.currentTarget.querySelector('button[type="submit"]');
                        const updated = await run(button, 'Saving…', () => api('/inventory/scans/' + encodeURIComponent(id), { method: 'PATCH', body: { sequence: fix.value.trim() } }));
                        if (!updated) return;
                        notify('Scan corrected. Stock was adjusted by the difference.', 'success');
                        drawHistory(); openScan(id);
                    },
                }, field('Correct the sequence (admin)', fix), el('div', { class: 'form-actions' }, el('button', { type: 'submit', class: 'small' }, 'Save correction'), el('span', { class: 'endpoint' }, 'PATCH /api/inventory/scans/{id}'))) : null;
                detailHolder.replaceChildren(panel({ icon: '🧾', title: 'Scan details', endpoint: 'GET /api/inventory/scans/{id}', span: 'span-all' },
                    kv([['Scan ID', copyChip(s.id)], ['When', formatDate(s.timestamp)], ['Product', s.productName], ['Input', el('span', { class: 'mono' }, s.input)],
                        ['Boxes', s.output], ['Scanned by', s.scannedBy], ['Source IP', s.sourceIp || '—']]),
                    correct,
                    el('div', { class: 'form-actions' }, el('button', { type: 'button', class: 'ghost small', onclick: () => detailHolder.replaceChildren() }, 'Close'))));
                detailHolder.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
            } catch (error) { detailHolder.replaceChildren(); handleError(error); }
        }

        async function drawHistory() {
            try {
                const scans = await api('/inventory/scans');
                scans.sort((a, b) => new Date(b.timestamp) - new Date(a.timestamp));
                historyHolder.replaceChildren(scans.length
                    ? el('div', { class: 'table-scroll' }, el('table', { class: 'data' },
                        el('thead', {}, el('tr', {}, el('th', {}, 'When'), el('th', {}, 'Product'), el('th', {}, 'Sequence'), el('th', {}, 'Boxes'), el('th', {}, 'By'))),
                        el('tbody', {}, scans.map((s) => el('tr', { class: 'clickable', onclick: () => openScan(s.id) },
                            el('td', {}, formatDate(s.timestamp)), el('td', {}, s.productName), el('td', { class: 'mono' }, s.input),
                            el('td', {}, s.output), el('td', {}, s.scannedBy))))))
                    : el('p', { class: 'empty-mini' }, 'No scans yet.'));
            } catch (error) { historyHolder.replaceChildren(errorText(error.message, drawHistory)); }
        }

        const clearAll = hasRole('ADMIN') ? confirmButton('Clear history', 'Click again to delete all', async (button) => {
            const ok = await run(button, 'Deleting…', async () => { await api('/inventory/scans', { method: 'DELETE' }); return true; });
            if (ok) { notify('Scan history cleared.', 'info'); detailHolder.replaceChildren(); drawHistory(); }
        }) : null;

        view.replaceChildren(view.firstChild,
            el('div', { class: 'dash-grid' },
                panel({ icon: '📦', title: 'Receive a delivery', sub: 'Decodes the barcode and adds the units to stock.', endpoint: 'POST /api/inventory/scans' }, receive),
                panel({ icon: '🚚', title: 'Update an order', sub: 'Paste the order ID from the customer or the orders list.', endpoint: 'PATCH /api/orders/{id}/status' }, statusForm),
                el('div', { class: 'span-all' }, detailHolder),
                panel({ icon: '🕘', title: 'Scan history', sub: 'Click a scan to see its details.', endpoint: 'GET /api/inventory/scans', span: 'span-all' },
                    clearAll ? el('div', { class: 'form-actions' }, clearAll, el('span', { class: 'endpoint' }, 'DELETE /api/inventory/scans')) : null,
                    historyHolder)));
        drawHistory();
    }

    // ---------- admin ----------

    function bars(items, labelOf, valueOf, format) {
        if (!items.length) return el('p', { class: 'empty-mini' }, 'No data yet.');
        const max = Math.max(...items.map((i) => Number(valueOf(i)) || 0), 1);
        return el('div', { class: 'bars' }, items.map((i) => {
            const fill = el('div', { class: 'bar-fill' });
            requestAnimationFrame(() => { fill.style.width = `${Math.max(2, (Number(valueOf(i)) / max) * 100)}%`; });
            return el('div', { class: 'bar-row' },
                el('span', { class: 'bar-label' }, labelOf(i)), el('span', { class: 'bar-value' }, format(valueOf(i))),
                el('div', { class: 'bar-track' }, fill));
        }));
    }

    async function renderAdmin() {
        const view = $('view-admin');
        if (!hasRole('ADMIN')) { view.replaceChildren(stateBox({ icon: '🔒', title: 'Admins only' })); return; }
        view.replaceChildren(dashHero('Admin console', 'Run the store', 'Sales reports, stock alerts, account roles and vendor approval.'), loading('Loading reports…'));

        let top, byVendor, byCategory, low;
        try {
            [top, byVendor, byCategory, low] = await Promise.all([
                api('/admin/reports/top-products'), api('/admin/reports/revenue-by-vendor'),
                api('/admin/reports/revenue-by-category'), api('/admin/reports/low-stock')]);
        } catch (error) { view.lastChild.replaceWith(errorText(error.message, renderAdmin)); handleError(error); return; }

        const revenue = byCategory.reduce((a, r) => a + Number(r.revenue || 0), 0);
        const sold = top.reduce((a, r) => a + Number(r.quantitySold || 0), 0);

        // role change
        const userId = el('input', { type: 'text', class: 'mono', placeholder: 'Account ID', required: true });
        const role = selectEl([['CUSTOMER', 'Customer'], ['VENDOR', 'Vendor'], ['STAFF', 'Staff'], ['ADMIN', 'Admin']]);
        const roleOut = el('div');
        const roleForm = el('form', {
            onsubmit: async (event) => {
                event.preventDefault();
                const button = event.currentTarget.querySelector('button[type="submit"]');
                const u = await run(button, 'Saving…', () => api(`/admin/users/${encodeURIComponent(userId.value.trim())}/role`, { method: 'PATCH', body: { role: role.value } }));
                if (!u) return;
                notify(`${u.email} is now ${label(u.role)}.`, 'success');
                roleOut.replaceChildren(resultBox('ok', kv([['Name', u.fullName], ['Email', u.email], ['Role', label(u.role)]])));
            },
        }, el('div', { class: 'form-grid' }, field('Account ID', userId, 'full'), field('New role', role, 'full')),
        el('p', { class: 'fine' }, 'Users find their account ID on their My account page.'),
        el('div', { class: 'form-actions' }, el('button', { type: 'submit' }, 'Change role')), roleOut);

        // vendor status
        let shops = [];
        try {
            const all = await api('/admin/vendors');
            shops = all.map((s) => [s.id, s.shopName]);
        } catch (ignored) { /* list is optional */ }
        const vendorId = el('input', { type: 'text', class: 'mono', placeholder: 'Shop ID', list: 'admin-shop-ids', required: true });
        const vendorList = el('datalist', { id: 'admin-shop-ids' }, shops.map(([id, n]) => el('option', { value: id }, n)));
        const vStatus = selectEl([['APPROVED', '✅ Approve'], ['BLOCKED', '⛔ Block']]);
        const vendorOut = el('div');
        const vendorForm = el('form', {
            onsubmit: async (event) => {
                event.preventDefault();
                const button = event.currentTarget.querySelector('button[type="submit"]');
                const v = await run(button, 'Saving…', () => api(`/admin/vendors/${encodeURIComponent(vendorId.value.trim())}/status`, { method: 'PATCH', body: { status: vStatus.value } }));
                if (!v) return;
                notify(`${v.shopName} is now ${label(v.status)}.`, 'success');
                vendorOut.replaceChildren(resultBox('ok', kv([['Shop', v.shopName], ['Status', label(v.status)], ['Owner ID', v.ownerId]])));
            },
        }, el('div', { class: 'form-grid' }, field('Shop ID', el('div', {}, vendorId, vendorList), 'full'), field('Decision', vStatus, 'full')),
        el('p', { class: 'fine' }, 'All shops are listed, including new ones waiting for approval.'),
        el('div', { class: 'form-actions' }, el('button', { type: 'submit', class: 'btn-dark' }, 'Save decision')), vendorOut);

        view.replaceChildren(view.firstChild,
            el('div', { class: 'stats' },
                el('div', { class: 'stat' }, el('small', {}, 'Revenue'), el('b', {}, money(revenue))),
                el('div', { class: 'stat' }, el('small', {}, 'Units sold (top 5)'), el('b', {}, String(sold))),
                el('div', { class: 'stat' }, el('small', {}, 'Selling shops'), el('b', {}, String(byVendor.length))),
                el('div', { class: 'stat' }, el('small', {}, 'Low-stock items'), el('b', {}, String(low.length)))),
            el('div', { class: 'dash-grid' },
                panel({ icon: '🏆', title: 'Top 5 products', endpoint: 'GET /api/admin/reports/top-products' },
                    bars(top, (r) => r.name, (r) => r.quantitySold, (v) => `${v} sold`)),
                panel({ icon: '⚠️', title: 'Low stock', sub: 'Fewer than 5 units left.', endpoint: 'GET /api/admin/reports/low-stock' },
                    low.length ? el('table', { class: 'data' }, el('tbody', {}, low.map((r) => el('tr', {},
                        el('td', {}, productCell(state.products.get(r.productId) || { name: r.name })),
                        el('td', { class: 'num' }, el('span', { class: `badge ${r.stock < 1 ? 'out' : 'low'}` }, `${r.stock} left`))))))
                        : el('p', { class: 'empty-mini' }, 'Everything is well stocked. 🎉')),
                panel({ icon: '🏪', title: 'Revenue by vendor', endpoint: 'GET /api/admin/reports/revenue-by-vendor' },
                    bars(byVendor, (r) => r.shopName, (r) => r.revenue, (v) => money(v))),
                panel({ icon: '🗂️', title: 'Revenue by category', endpoint: 'GET /api/admin/reports/revenue-by-category' },
                    bars(byCategory, (r) => `${icon(r.category)} ${label(r.category)}`, (r) => r.revenue, (v) => money(v))),
                panel({ icon: '👥', title: 'Change a user’s role', endpoint: 'PATCH /api/admin/users/{id}/role' }, roleForm),
                panel({ icon: '✅', title: 'Approve or block a vendor', endpoint: 'PATCH /api/admin/vendors/{id}/status' }, vendorForm)));
    }

    // ---------- start ----------

    function init() {
        for (const tab of document.querySelectorAll('.tab')) {
            tab.addEventListener('click', () => showView(tab.dataset.view));
        }
        $('signin-form').addEventListener('submit', onSignIn);
        $('signin-toggle').addEventListener('click', (event) => { event.stopPropagation(); toggleSignIn(); });
        $('signin-pop').addEventListener('click', (event) => event.stopPropagation());
        $('register-form').addEventListener('submit', onRegister);
        for (const b of document.querySelectorAll('#auth-mode .seg-btn')) b.addEventListener('click', () => setAuthMode(b.dataset.mode));
        for (const b of document.querySelectorAll('#reg-role .seg-btn')) {
            b.addEventListener('click', () => {
                for (const o of document.querySelectorAll('#reg-role .seg-btn')) o.classList.toggle('active', o === b);
                $('reg-shop').hidden = b.dataset.role !== 'VENDOR';
                $('reg-shop').required = b.dataset.role === 'VENDOR';
            });
        }
        $('profile-btn').addEventListener('click', () => showView('account'));
        document.addEventListener('click', () => toggleSignIn(false));
        $('signout-btn').addEventListener('click', () => {
            signOut();
            notify('Signed out.', 'info');
        });
        $('filters').addEventListener('submit', (event) => {
            event.preventDefault();
            state.page = 0;
            loadProducts();
        });
        for (const chip of document.querySelectorAll('.chip')) {
            chip.addEventListener('click', () => {
                $('f-category').value = chip.dataset.category;
                syncChips();
                state.page = 0;
                if (state.view !== 'shop') showView('shop');
                loadProducts();
            });
        }
        for (const id of ['f-sort', 'f-min', 'f-max']) {
            $(id).addEventListener('change', () => { state.page = 0; loadProducts(); });
        }
        $('f-reset').addEventListener('click', resetFilters);
        $('prev-page').addEventListener('click', () => {
            if (state.page > 0) { state.page -= 1; loadProducts(); $('results-title').scrollIntoView({ block: 'center' }); }
        });
        $('next-page').addEventListener('click', () => {
            if (state.page + 1 < state.totalPages) { state.page += 1; loadProducts(); $('results-title').scrollIntoView({ block: 'center' }); }
        });

        renderAccount();
        updateCartCount();
        loadProducts();
    }

    document.addEventListener('DOMContentLoaded', init);
})();
