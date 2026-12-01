/* ==========================================================================
   CanteenEase - Shared Frontend Utilities (Fetch API, Cart, Auth Navbar)
   ========================================================================== */

const CanteenApp = (function () {
    const CART_STORAGE_KEY = 'canteenease_cart_v1';

    function getAppBase() {
        const path = window.location.pathname;
        const markers = [
            '/staff/',
            '/index.html',
            '/login.html',
            '/register.html',
            '/menu.html',
            '/cart.html',
            '/checkout.html',
            '/order-confirmation.html',
            '/my-orders.html',
            '/order-tracking.html'
        ];
        for (const marker of markers) {
            const idx = path.indexOf(marker);
            if (idx !== -1) {
                return path.slice(0, idx);
            }
        }
        return path.endsWith('/') ? path.slice(0, -1) : '';
    }

    function url(relativePath) {
        const base = getAppBase();
        const clean = relativePath.startsWith('/') ? relativePath : '/' + relativePath;
        return base + clean;
    }

    async function apiFetch(endpoint, options = {}) {
        const config = {
            credentials: 'same-origin',
            headers: {
                'Content-Type': 'application/json',
                ...(options.headers || {})
            },
            ...options
        };

        const response = await fetch(url(endpoint), config);
        let payload = null;
        try {
            payload = await response.json();
        } catch (e) {
            payload = { success: false, error: 'Unexpected server response.' };
        }

        if (!response.ok || (payload && payload.success === false)) {
            const message = (payload && payload.error) ? payload.error : 'Request failed (' + response.status + ')';
            const error = new Error(message);
            error.status = response.status;
            throw error;
        }
        return payload;
    }

    function escapeHtml(value) {
        if (value === null || value === undefined) return '';
        return String(value)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    function formatCurrency(amount) {
        const num = Number(amount || 0);
        return '\u20B9' + num.toFixed(2);
    }

    function formatDateTime(value) {
        if (!value) return '-';
        const d = new Date(value);
        if (isNaN(d.getTime())) return String(value);
        return d.toLocaleString('en-IN', {
            day: '2-digit',
            month: 'short',
            year: 'numeric',
            hour: '2-digit',
            minute: '2-digit'
        });
    }

    function statusBadgeHtml(status) {
        const safe = escapeHtml(status || 'RECEIVED');
        return `<span class="status-badge status-${safe}">${safe}</span>`;
    }

    function showToast(message, isError = false) {
        let container = document.getElementById('toast-container');
        if (!container) {
            container = document.createElement('div');
            container.id = 'toast-container';
            container.className = 'toast-container';
            document.body.appendChild(container);
        }
        const toast = document.createElement('div');
        toast.className = 'toast' + (isError ? ' toast-error' : '');
        toast.textContent = message;
        container.appendChild(toast);
        setTimeout(() => toast.remove(), 3200);
    }

    // ----------------------------------------------------------------------
    // Shopping Cart (localStorage)
    // ----------------------------------------------------------------------
    const Cart = {
        getItems() {
            try {
                const raw = localStorage.getItem(CART_STORAGE_KEY);
                const parsed = raw ? JSON.parse(raw) : [];
                return Array.isArray(parsed) ? parsed : [];
            } catch (e) {
                return [];
            }
        },

        saveItems(items) {
            localStorage.setItem(CART_STORAGE_KEY, JSON.stringify(items));
            updateCartBadge();
        },

        addItem(item, qty = 1) {
            const items = this.getItems();
            const existing = items.find(i => i.itemId === item.itemId);
            if (existing) {
                existing.quantity += qty;
                existing.price = Number(item.price);
                existing.itemName = item.itemName;
                existing.imagePath = item.imagePath;
            } else {
                items.push({
                    itemId: item.itemId,
                    itemName: item.itemName,
                    price: Number(item.price),
                    imagePath: item.imagePath || 'assets/images/default-food.svg',
                    categoryName: item.categoryName || '',
                    quantity: qty
                });
            }
            this.saveItems(items);
            showToast(`Added "${item.itemName}" to cart`);
        },

        updateQuantity(itemId, delta) {
            const items = this.getItems();
            const target = items.find(i => i.itemId === itemId);
            if (!target) return;
            target.quantity += delta;
            if (target.quantity <= 0) {
                this.removeItem(itemId);
            } else {
                this.saveItems(items);
            }
        },

        removeItem(itemId) {
            const filtered = this.getItems().filter(i => i.itemId !== itemId);
            this.saveItems(filtered);
        },

        clear() {
            localStorage.removeItem(CART_STORAGE_KEY);
            updateCartBadge();
        },

        getCount() {
            return this.getItems().reduce((sum, i) => sum + (Number(i.quantity) || 0), 0);
        }
    };

    function updateCartBadge() {
        const badge = document.getElementById('nav-cart-badge');
        if (badge) {
            badge.textContent = Cart.getCount();
        }
    }

    // ----------------------------------------------------------------------
    // Session & Navbar
    // ----------------------------------------------------------------------
    async function getCurrentUser() {
        try {
            const res = await apiFetch('/api/auth/me', { method: 'GET' });
            if (res.data && res.data.authenticated) {
                return res.data.user;
            }
            return null;
        } catch (e) {
            return null;
        }
    }

    async function logout() {
        try {
            await apiFetch('/api/auth/logout', { method: 'POST' });
        } catch (e) {
            // ignore and redirect
        }
        window.location.href = url('/login.html');
    }

    async function initNavbar(activePage) {
        const navContainer = document.getElementById('navbar-mount');
        if (!navContainer) return null;

        const user = await getCurrentUser();
        const isStaff = user && user.role === 'STAFF';

        navContainer.innerHTML = `
            <header class="navbar">
                <div class="container navbar-inner">
                    <a class="brand" href="${url('/index.html')}">
                        <span class="brand-mark">CE</span>
                        <span>CanteenEase</span>
                    </a>
                    <button class="nav-toggle" id="nav-toggle-btn" aria-label="Toggle Menu">&#9776;</button>
                    <ul class="nav-links" id="nav-links-list">
                        <li><a href="${url('/index.html')}" class="${activePage === 'home' ? 'active' : ''}">Home</a></li>
                        <li><a href="${url('/menu.html')}" class="${activePage === 'menu' ? 'active' : ''}">Menu</a></li>
                        <li>
                            <a href="${url('/cart.html')}" class="${activePage === 'cart' ? 'active' : ''}">
                                My Cart <span class="cart-badge" id="nav-cart-badge">${Cart.getCount()}</span>
                            </a>
                        </li>
                        ${user && user.role === 'STUDENT' ? `
                            <li><a href="${url('/my-orders.html')}" class="${activePage === 'orders' ? 'active' : ''}">My Orders</a></li>
                        ` : ''}
                        ${isStaff ? `
                            <li><a href="${url('/staff/dashboard.html')}">Staff Dashboard</a></li>
                        ` : ''}
                        ${user ? `
                            <li><span class="nav-user-pill">${escapeHtml(user.fullName)}</span></li>
                            <li><button type="button" class="nav-btn-link" id="nav-logout-btn">Logout</button></li>
                        ` : `
                            <li><a href="${url('/login.html')}" class="${activePage === 'login' ? 'active' : ''}">Login</a></li>
                            <li><a href="${url('/register.html')}" class="btn btn-primary btn-sm">Register</a></li>
                        `}
                    </ul>
                </div>
            </header>
        `;

        const toggleBtn = document.getElementById('nav-toggle-btn');
        const linksList = document.getElementById('nav-links-list');
        if (toggleBtn && linksList) {
            toggleBtn.addEventListener('click', () => linksList.classList.toggle('open'));
        }

        const logoutBtn = document.getElementById('nav-logout-btn');
        if (logoutBtn) {
            logoutBtn.addEventListener('click', logout);
        }

        return user;
    }

    return {
        url,
        apiFetch,
        escapeHtml,
        formatCurrency,
        formatDateTime,
        statusBadgeHtml,
        showToast,
        Cart,
        updateCartBadge,
        getCurrentUser,
        logout,
        initNavbar
    };
})();
