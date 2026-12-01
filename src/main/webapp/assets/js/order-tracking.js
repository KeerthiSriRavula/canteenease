/* ==========================================================================
   CanteenEase - Order Tracking Page Logic
   ========================================================================== */

document.addEventListener('DOMContentLoaded', async () => {
    const user = await CanteenApp.initNavbar('orders');
    const container = document.getElementById('tracking-content');

    if (!user) {
        window.location.href = CanteenApp.url('/login.html');
        return;
    }

    const params = new URLSearchParams(window.location.search);
    const orderId = params.get('orderId');

    if (!orderId) {
        container.innerHTML = `
            <div class="empty-state">
                <p style="margin-bottom: 14px;">Select an order from My Orders to track its preparation status.</p>
                <a href="${CanteenApp.url('/my-orders.html')}" class="btn btn-primary">Go to My Orders</a>
            </div>
        `;
        return;
    }

    await loadTracking();

    async function loadTracking() {
        container.innerHTML = '<div class="loading-state">Checking latest order status...</div>';
        try {
            const res = await CanteenApp.apiFetch('/api/orders/' + encodeURIComponent(orderId), { method: 'GET' });
            const order = res.data;

            const steps = ['RECEIVED', 'PREPARING', 'READY', 'COLLECTED'];
            const labels = {
                RECEIVED: 'Order Received',
                PREPARING: 'Preparing',
                READY: 'Ready for Pickup',
                COLLECTED: 'Collected'
            };

            const currentIndex = steps.indexOf(order.orderStatus);
            const isCancelled = order.orderStatus === 'CANCELLED';

            const stepperHtml = isCancelled
                ? `<div class="alert alert-error" style="margin: 20px 0;">This order was cancelled.</div>`
                : `
                    <div class="progress-stepper">
                        ${steps.map((st, idx) => {
                            let cls = 'step-item';
                            if (idx < currentIndex) cls += ' done';
                            else if (idx === currentIndex) cls += ' current';
                            return `
                                <div class="${cls}">
                                    <div class="step-num">${idx + 1}</div>
                                    <div class="step-title">${labels[st]}</div>
                                </div>
                            `;
                        }).join('')}
                    </div>
                `;

            const itemsHtml = (order.items || []).map(i => `
                <tr>
                    <td>${CanteenApp.escapeHtml(i.itemName)}</td>
                    <td>${i.quantity}</td>
                    <td>${CanteenApp.formatCurrency(i.unitPrice)}</td>
                    <td style="text-align: right; font-weight: 600;">${CanteenApp.formatCurrency(i.subtotal)}</td>
                </tr>
            `).join('');

            container.innerHTML = `
                <div class="card" style="max-width: 780px; margin: 0 auto;">
                    <div class="section-header">
                        <div>
                            <div style="font-size: 0.85rem; color: var(--text-secondary);">Order Token</div>
                            <h2 style="font-size: 1.6rem; color: var(--accent-teal-dark);">
                                ${CanteenApp.escapeHtml(order.orderCode)}
                            </h2>
                        </div>
                        <div style="display: flex; align-items: center; gap: 10px;">
                            ${CanteenApp.statusBadgeHtml(order.orderStatus)}
                            <button type="button" id="refresh-status-btn" class="btn btn-secondary btn-sm">
                                Refresh Status
                            </button>
                        </div>
                    </div>

                    ${stepperHtml}

                    <div style="margin: 14px 0; font-size: 0.9rem; color: var(--text-secondary);">
                        Ordered: ${CanteenApp.formatDateTime(order.orderDate)} &bull;
                        Payment: Pay at Counter (${CanteenApp.escapeHtml(order.paymentStatus)})
                    </div>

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
                            <tbody>${itemsHtml}</tbody>
                        </table>
                    </div>

                    <div class="summary-total" style="margin-top: 14px;">
                        <span>Total Bill</span>
                        <span>${CanteenApp.formatCurrency(order.totalAmount)}</span>
                    </div>

                    <div style="margin-top: 20px; display: flex; gap: 10px; flex-wrap: wrap;">
                        <a href="${CanteenApp.url('/my-orders.html')}" class="btn btn-secondary">Back to My Orders</a>
                    </div>
                </div>
            `;

            document.getElementById('refresh-status-btn').addEventListener('click', loadTracking);
        } catch (err) {
            container.innerHTML = `<div class="alert alert-error">${CanteenApp.escapeHtml(err.message)}</div>`;
        }
    }
});
