/* ==========================================================================
   CanteenEase - Checkout & Order Placement Page Logic
   ========================================================================== */

document.addEventListener('DOMContentLoaded', async () => {
    const user = await CanteenApp.initNavbar('cart');
    const container = document.getElementById('checkout-content');

    if (!user) {
        window.location.href = CanteenApp.url('/login.html?redirect=checkout');
        return;
    }

    if (user.role !== 'STUDENT') {
        container.innerHTML = `
            <div class="alert alert-error">
                Only registered students can place food orders.
            </div>
        `;
        return;
    }

    const cartItems = CanteenApp.Cart.getItems();
    if (cartItems.length === 0) {
        container.innerHTML = `
            <div class="empty-state">
                <h3 style="margin-bottom: 8px;">No items in your cart</h3>
                <p style="margin-bottom: 16px;">Please add food items from the menu before checking out.</p>
                <a href="${CanteenApp.url('/menu.html')}" class="btn btn-primary">Go to Menu</a>
            </div>
        `;
        return;
    }

    // Fetch live prices from database before displaying checkout summary
    let liveMap = new Map();
    try {
        const menuRes = await CanteenApp.apiFetch('/api/menu', { method: 'GET' });
        liveMap = new Map((menuRes.data || []).map(i => [i.itemId, i]));
    } catch (err) {
        container.innerHTML = `<div class="alert alert-error">${CanteenApp.escapeHtml(err.message)}</div>`;
        return;
    }

    let total = 0;
    const summaryRows = cartItems.map(item => {
        const dbItem = liveMap.get(item.itemId);
        const price = dbItem ? Number(dbItem.price) : Number(item.price);
        const unavailableNote = dbItem ? '' : ' <span class="status-badge status-CANCELLED">Unavailable</span>';
        const lineTotal = price * item.quantity;
        total += lineTotal;
        return `
            <tr>
                <td>${CanteenApp.escapeHtml(dbItem ? dbItem.itemName : item.itemName)}${unavailableNote}</td>
                <td>${item.quantity}</td>
                <td>${CanteenApp.formatCurrency(price)}</td>
                <td style="text-align: right; font-weight: 600;">${CanteenApp.formatCurrency(lineTotal)}</td>
            </tr>
        `;
    }).join('');

    container.innerHTML = `
        <div id="checkout-error" class="alert alert-error" style="display: none;"></div>
        <div class="split-layout">
            <div class="card">
                <h2 style="font-size: 1.15rem; margin-bottom: 14px;">Order Items Review</h2>
                <div class="table-wrap">
                    <table class="data-table">
                        <thead>
                            <tr>
                                <th>Food Item</th>
                                <th>Qty</th>
                                <th>Unit Price</th>
                                <th style="text-align: right;">Subtotal</th>
                            </tr>
                        </thead>
                        <tbody>${summaryRows}</tbody>
                    </table>
                </div>
            </div>

            <div class="card">
                <h2 style="font-size: 1.15rem; margin-bottom: 14px;">Student & Payment Details</h2>
                <div class="summary-row">
                    <span>Student Name</span>
                    <strong style="color: var(--text-primary);">${CanteenApp.escapeHtml(user.fullName)}</strong>
                </div>
                <div class="summary-row">
                    <span>Email</span>
                    <span>${CanteenApp.escapeHtml(user.email)}</span>
                </div>
                ${user.studentRegistrationNumber ? `
                    <div class="summary-row">
                        <span>Reg. Number</span>
                        <span>${CanteenApp.escapeHtml(user.studentRegistrationNumber)}</span>
                    </div>
                ` : ''}
                <div class="summary-row">
                    <span>Payment Method</span>
                    <strong style="color: var(--accent-teal-dark);">Pay at Counter</strong>
                </div>
                <div class="summary-total">
                    <span>Final Payable Total</span>
                    <span>${CanteenApp.formatCurrency(total)}</span>
                </div>
                <p style="font-size: 0.84rem; color: var(--text-secondary); margin-top: 10px;">
                    Final prices and availability are verified securely on the server when confirming.
                </p>
                <div style="margin-top: 18px; display: flex; flex-direction: column; gap: 10px;">
                    <button type="button" id="confirm-order-btn" class="btn btn-primary btn-lg">
                        Confirm & Place Order
                    </button>
                    <a href="${CanteenApp.url('/cart.html')}" class="btn btn-secondary">Back to Cart</a>
                </div>
            </div>
        </div>
    `;

    const confirmBtn = document.getElementById('confirm-order-btn');
    const errorBox = document.getElementById('checkout-error');

    confirmBtn.addEventListener('click', async () => {
        errorBox.style.display = 'none';
        confirmBtn.disabled = true;
        confirmBtn.textContent = 'Placing Order...';

        try {
            const payload = {
                items: cartItems.map(i => ({ itemId: i.itemId, quantity: i.quantity }))
            };
            const res = await CanteenApp.apiFetch('/api/orders', {
                method: 'POST',
                body: JSON.stringify(payload)
            });

            CanteenApp.Cart.clear();
            const orderId = res.data.orderId;
            window.location.href = CanteenApp.url('/order-confirmation.html?orderId=' + orderId);
        } catch (err) {
            errorBox.textContent = err.message;
            errorBox.style.display = 'block';
            confirmBtn.disabled = false;
            confirmBtn.textContent = 'Confirm & Place Order';
        }
    });
});
