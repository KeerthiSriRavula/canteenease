/* ==========================================================================
   CanteenEase - Shopping Cart Page Logic
   ========================================================================== */

document.addEventListener('DOMContentLoaded', async () => {
    const currentUser = await CanteenApp.initNavbar('cart');
    await syncCartWithDatabasePrices();
    renderCart(currentUser);
});

async function syncCartWithDatabasePrices() {
    const cartItems = CanteenApp.Cart.getItems();
    if (cartItems.length === 0) return;

    try {
        const res = await CanteenApp.apiFetch('/api/menu', { method: 'GET' });
        const availableMap = new Map((res.data || []).map(item => [item.itemId, item]));
        const updated = [];
        let removedUnavailable = false;

        for (const c of cartItems) {
            const live = availableMap.get(c.itemId);
            if (live) {
                updated.push({
                    ...c,
                    itemName: live.itemName,
                    price: Number(live.price),
                    imagePath: live.imagePath
                });
            } else {
                removedUnavailable = true;
            }
        }
        CanteenApp.Cart.saveItems(updated);
        if (removedUnavailable) {
            const notice = document.getElementById('cart-notice');
            if (notice) {
                notice.className = 'alert alert-info';
                notice.textContent = 'Some unavailable items were removed from your cart.';
                notice.style.display = 'block';
            }
        }
    } catch (e) {
        // Keep cached cart if menu fetch temporarily fails
    }
}

function renderCart(currentUser) {
    const container = document.getElementById('cart-content');
    const items = CanteenApp.Cart.getItems();

    if (items.length === 0) {
        container.innerHTML = `
            <div class="empty-state">
                <h3 style="margin-bottom: 8px;">Your cart is empty</h3>
                <p style="margin-bottom: 18px;">Explore the canteen menu and add fresh items to pre-order.</p>
                <a href="${CanteenApp.url('/menu.html')}" class="btn btn-primary">Browse Menu</a>
            </div>
        `;
        return;
    }

    let subtotal = 0;
    let totalItems = 0;
    const rowsHtml = items.map(item => {
        const lineTotal = Number(item.price) * Number(item.quantity);
        subtotal += lineTotal;
        totalItems += Number(item.quantity);
        return `
            <div class="cart-item-row">
                <div class="cart-item-info">
                    <img class="cart-item-thumb" src="${CanteenApp.url('/' + CanteenApp.escapeHtml(item.imagePath))}"
                         alt="${CanteenApp.escapeHtml(item.itemName)}">
                    <div>
                        <div style="font-weight: 700;">${CanteenApp.escapeHtml(item.itemName)}</div>
                        <div style="font-size: 0.88rem; color: var(--text-secondary);">
                            Unit price: ${CanteenApp.formatCurrency(item.price)}
                        </div>
                    </div>
                </div>
                <div style="display: flex; align-items: center; gap: 16px; flex-wrap: wrap;">
                    <div class="qty-control">
                        <button type="button" class="qty-dec" data-id="${item.itemId}" aria-label="Decrease">-</button>
                        <span>${item.quantity}</span>
                        <button type="button" class="qty-inc" data-id="${item.itemId}" aria-label="Increase">+</button>
                    </div>
                    <div style="min-width: 84px; text-align: right; font-weight: 700;">
                        ${CanteenApp.formatCurrency(lineTotal)}
                    </div>
                    <button type="button" class="btn btn-danger btn-sm remove-item-btn" data-id="${item.itemId}">
                        Remove
                    </button>
                </div>
            </div>
        `;
    }).join('');

    const isStaff = currentUser && currentUser.role === 'STAFF';

    container.innerHTML = `
        <div class="split-layout">
            <div class="card">
                <div class="section-header" style="margin-bottom: 12px;">
                    <h2 style="font-size: 1.15rem;">Selected Food Items (${totalItems})</h2>
                    <button type="button" id="clear-cart-btn" class="btn btn-secondary btn-sm">Clear Cart</button>
                </div>
                ${rowsHtml}
            </div>
            <div class="card">
                <h2 style="font-size: 1.15rem; margin-bottom: 14px;">Order Summary</h2>
                <div class="summary-row">
                    <span>Items (${totalItems})</span>
                    <span>${CanteenApp.formatCurrency(subtotal)}</span>
                </div>
                <div class="summary-row">
                    <span>Payment Method</span>
                    <span>Pay at Counter</span>
                </div>
                <div class="summary-total">
                    <span>Total Amount</span>
                    <span>${CanteenApp.formatCurrency(subtotal)}</span>
                </div>
                <div style="margin-top: 20px; display: flex; flex-direction: column; gap: 10px;">
                    ${isStaff ? `
                        <div class="alert alert-info" style="margin-bottom: 0;">
                            Staff accounts cannot place student orders. Please log in as a student.
                        </div>
                    ` : `
                        <button type="button" id="proceed-checkout-btn" class="btn btn-primary btn-lg">
                            Proceed to Checkout
                        </button>
                    `}
                    <a href="${CanteenApp.url('/menu.html')}" class="btn btn-secondary">Add More Items</a>
                </div>
            </div>
        </div>
    `;

    container.querySelectorAll('.qty-inc').forEach(btn => {
        btn.addEventListener('click', () => {
            CanteenApp.Cart.updateQuantity(Number(btn.getAttribute('data-id')), 1);
            renderCart(currentUser);
        });
    });

    container.querySelectorAll('.qty-dec').forEach(btn => {
        btn.addEventListener('click', () => {
            CanteenApp.Cart.updateQuantity(Number(btn.getAttribute('data-id')), -1);
            renderCart(currentUser);
        });
    });

    container.querySelectorAll('.remove-item-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            CanteenApp.Cart.removeItem(Number(btn.getAttribute('data-id')));
            renderCart(currentUser);
        });
    });

    const clearBtn = document.getElementById('clear-cart-btn');
    if (clearBtn) {
        clearBtn.addEventListener('click', () => {
            CanteenApp.Cart.clear();
            renderCart(currentUser);
        });
    }

    const checkoutBtn = document.getElementById('proceed-checkout-btn');
    if (checkoutBtn) {
        checkoutBtn.addEventListener('click', () => {
            if (!currentUser) {
                window.location.href = CanteenApp.url('/login.html?redirect=checkout');
                return;
            }
            window.location.href = CanteenApp.url('/checkout.html');
        });
    }
}
