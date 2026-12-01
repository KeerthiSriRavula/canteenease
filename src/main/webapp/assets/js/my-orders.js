/* ==========================================================================
   CanteenEase - My Orders History & Details Page Logic
   ========================================================================== */

document.addEventListener('DOMContentLoaded', async () => {
    const user = await CanteenApp.initNavbar('orders');
    const container = document.getElementById('my-orders-content');

    if (!user) {
        window.location.href = CanteenApp.url('/login.html');
        return;
    }

    if (user.role !== 'STUDENT') {
        container.innerHTML = `<div class="alert alert-info">Order history is available for student accounts.</div>`;
        return;
    }

    const modal = document.getElementById('order-detail-modal');
    const modalBody = document.getElementById('order-detail-body');
    const closeModalBtn = document.getElementById('close-detail-modal');

    closeModalBtn.addEventListener('click', () => modal.classList.remove('open'));
    modal.addEventListener('click', (e) => {
        if (e.target === modal) modal.classList.remove('open');
    });

    await loadMyOrders();

    async function loadMyOrders() {
        container.innerHTML = '<div class="loading-state">Loading your orders...</div>';
        try {
            const res = await CanteenApp.apiFetch('/api/orders/my-orders', { method: 'GET' });
            const orders = res.data || [];

            if (orders.length === 0) {
                container.innerHTML = `
                    <div class="empty-state">
                        <h3 style="margin-bottom: 8px;">You haven't placed any orders yet</h3>
                        <p style="margin-bottom: 16px;">Order ahead from the canteen menu and skip the counter rush.</p>
                        <a href="${CanteenApp.url('/menu.html')}" class="btn btn-primary">Explore Menu</a>
                    </div>
                `;
                return;
            }

            const rows = orders.map(order => `
                <tr>
                    <td><strong>${CanteenApp.escapeHtml(order.orderCode)}</strong></td>
                    <td>${CanteenApp.formatDateTime(order.orderDate)}</td>
                    <td>${order.itemCount}</td>
                    <td><strong>${CanteenApp.formatCurrency(order.totalAmount)}</strong></td>
                    <td>${CanteenApp.escapeHtml(order.paymentStatus)}</td>
                    <td>${CanteenApp.statusBadgeHtml(order.orderStatus)}</td>
                    <td>
                        <div style="display: flex; flex-wrap: wrap; gap: 8px;">
                            <button type="button" class="btn btn-secondary btn-sm view-details-btn" data-id="${order.orderId}">
                                View Details
                            </button>
                            <a href="${CanteenApp.url('/order-tracking.html?orderId=' + order.orderId)}" class="btn btn-blue btn-sm">
                                Track
                            </a>
                            ${order.orderStatus === 'RECEIVED' ? `
                                <button type="button" class="btn btn-danger btn-sm cancel-order-btn" data-id="${order.orderId}">
                                    Cancel
                                </button>
                            ` : ''}
                        </div>
                    </td>
                </tr>
            `).join('');

            container.innerHTML = `
                <div class="card">
                    <div class="table-wrap">
                        <table class="data-table">
                            <thead>
                                <tr>
                                    <th>Order Token</th>
                                    <th>Order Date</th>
                                    <th>Items</th>
                                    <th>Total</th>
                                    <th>Payment</th>
                                    <th>Status</th>
                                    <th>Actions</th>
                                </tr>
                            </thead>
                            <tbody>${rows}</tbody>
                        </table>
                    </div>
                </div>
            `;

            container.querySelectorAll('.view-details-btn').forEach(btn => {
                btn.addEventListener('click', () => openOrderDetails(Number(btn.getAttribute('data-id'))));
            });

            container.querySelectorAll('.cancel-order-btn').forEach(btn => {
                btn.addEventListener('click', () => cancelOrder(Number(btn.getAttribute('data-id'))));
            });
        } catch (err) {
            container.innerHTML = `<div class="alert alert-error">${CanteenApp.escapeHtml(err.message)}</div>`;
        }
    }

    async function openOrderDetails(orderId) {
        modalBody.innerHTML = '<div class="loading-state">Loading order items...</div>';
        modal.classList.add('open');

        try {
            const res = await CanteenApp.apiFetch('/api/orders/' + orderId, { method: 'GET' });
            const order = res.data;
            const itemsRows = (order.items || []).map(i => `
                <tr>
                    <td>${CanteenApp.escapeHtml(i.itemName)}</td>
                    <td>${i.quantity}</td>
                    <td>${CanteenApp.formatCurrency(i.unitPrice)}</td>
                    <td style="text-align: right; font-weight: 600;">${CanteenApp.formatCurrency(i.subtotal)}</td>
                </tr>
            `).join('');

            modalBody.innerHTML = `
                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 14px;">
                    <div>
                        <div style="font-size: 0.85rem; color: var(--text-secondary);">Order Token</div>
                        <div style="font-size: 1.35rem; font-weight: 800; color: var(--accent-teal-dark);">
                            ${CanteenApp.escapeHtml(order.orderCode)}
                        </div>
                    </div>
                    ${CanteenApp.statusBadgeHtml(order.orderStatus)}
                </div>
                <p style="font-size: 0.88rem; color: var(--text-secondary); margin-bottom: 14px;">
                    Placed on ${CanteenApp.formatDateTime(order.orderDate)} &bull; Pay at Counter (${CanteenApp.escapeHtml(order.paymentStatus)})
                </p>
                <div class="table-wrap">
                    <table class="data-table">
                        <thead>
                            <tr>
                                <th>Item</th>
                                <th>Qty</th>
                                <th>Price</th>
                                <th style="text-align: right;">Subtotal</th>
                            </tr>
                        </thead>
                        <tbody>${itemsRows}</tbody>
                    </table>
                </div>
                <div class="summary-total" style="margin-top: 14px;">
                    <span>Total Bill</span>
                    <span>${CanteenApp.formatCurrency(order.totalAmount)}</span>
                </div>
            `;
        } catch (err) {
            modalBody.innerHTML = `<div class="alert alert-error">${CanteenApp.escapeHtml(err.message)}</div>`;
        }
    }

    async function cancelOrder(orderId) {
        if (!confirm('Are you sure you want to cancel this order?')) {
            return;
        }
        try {
            await CanteenApp.apiFetch(`/api/orders/${orderId}/cancel`, { method: 'PUT' });
            CanteenApp.showToast('Order cancelled successfully.');
            await loadMyOrders();
        } catch (err) {
            CanteenApp.showToast(err.message, true);
        }
    }
});
