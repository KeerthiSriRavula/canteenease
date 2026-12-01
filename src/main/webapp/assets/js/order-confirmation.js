/* ==========================================================================
   CanteenEase - Order Confirmation Page Logic
   ========================================================================== */

document.addEventListener('DOMContentLoaded', async () => {
    const user = await CanteenApp.initNavbar('orders');
    const container = document.getElementById('confirmation-content');

    if (!user) {
        window.location.href = CanteenApp.url('/login.html');
        return;
    }

    const params = new URLSearchParams(window.location.search);
    const orderId = params.get('orderId');
    if (!orderId) {
        container.innerHTML = `<div class="alert alert-error">Missing order reference.</div>`;
        return;
    }

    try {
        const res = await CanteenApp.apiFetch('/api/orders/' + encodeURIComponent(orderId), { method: 'GET' });
        const order = res.data;

        const itemsHtml = (order.items || []).map(item => `
            <tr>
                <td>${CanteenApp.escapeHtml(item.itemName)}</td>
                <td>${item.quantity}</td>
                <td>${CanteenApp.formatCurrency(item.unitPrice)}</td>
                <td style="text-align: right; font-weight: 600;">${CanteenApp.formatCurrency(item.subtotal)}</td>
            </tr>
        `).join('');

        container.innerHTML = `
            <div class="card" style="max-width: 720px; margin: 0 auto;">
                <div class="alert alert-success">
                    Your pre-order has been received by the canteen kitchen!
                </div>

                <div class="token-highlight">
                    <div class="token-label">Your Pickup Order Token</div>
                    <div class="token-code">${CanteenApp.escapeHtml(order.orderCode)}</div>
                    <p style="font-size: 0.9rem; color: var(--text-secondary); margin-top: 8px;">
                        Show this token at the canteen counter when collecting your food.
                    </p>
                </div>

                <div style="display: flex; flex-wrap: wrap; justify-content: space-between; gap: 12px; margin-bottom: 18px;">
                    <div>
                        <div style="font-size: 0.85rem; color: var(--text-secondary);">Order Date</div>
                        <strong>${CanteenApp.formatDateTime(order.orderDate)}</strong>
                    </div>
                    <div>
                        <div style="font-size: 0.85rem; color: var(--text-secondary);">Order Status</div>
                        ${CanteenApp.statusBadgeHtml(order.orderStatus)}
                    </div>
                    <div>
                        <div style="font-size: 0.85rem; color: var(--text-secondary);">Payment</div>
                        <strong>Pay at Counter (${CanteenApp.escapeHtml(order.paymentStatus)})</strong>
                    </div>
                </div>

                <div class="table-wrap">
                    <table class="data-table">
                        <thead>
                            <tr>
                                <th>Item</th>
                                <th>Qty</th>
                                <th>Unit Price</th>
                                <th style="text-align: right;">Subtotal</th>
                            </tr>
                        </thead>
                        <tbody>${itemsHtml}</tbody>
                    </table>
                </div>

                <div class="summary-total" style="margin-top: 16px;">
                    <span>Total Amount</span>
                    <span>${CanteenApp.formatCurrency(order.totalAmount)}</span>
                </div>

                <div style="display: flex; flex-wrap: wrap; gap: 12px; margin-top: 24px;">
                    <a href="${CanteenApp.url('/order-tracking.html?orderId=' + order.orderId)}" class="btn btn-primary">
                        Track Order Status
                    </a>
                    <a href="${CanteenApp.url('/my-orders.html')}" class="btn btn-secondary">
                        View All My Orders
                    </a>
                    <a href="${CanteenApp.url('/menu.html')}" class="btn btn-secondary">
                        Order More Food
                    </a>
                </div>
            </div>
        `;
    } catch (err) {
        container.innerHTML = `<div class="alert alert-error">${CanteenApp.escapeHtml(err.message)}</div>`;
    }
});
