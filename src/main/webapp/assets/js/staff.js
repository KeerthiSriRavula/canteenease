/* ==========================================================================
   CanteenEase - Staff Portal Logic (Dashboard, Orders, Pickup Queue, Menu)
   ========================================================================== */

const StaffApp = (function () {

    async function initStaffShell(activeKey) {
        const user = await CanteenApp.getCurrentUser();
        if (!user || user.role !== 'STAFF') {
            window.location.href = CanteenApp.url('/login.html?redirect=staff');
            return null;
        }

        const sidebar = document.getElementById('staff-sidebar-mount');
        if (sidebar) {
            sidebar.innerHTML = `
                <aside class="staff-sidebar">
                    <div>
                        <a class="brand" href="${CanteenApp.url('/staff/dashboard.html')}">
                            <span class="brand-mark">CE</span>
                            <span>CanteenEase</span>
                        </a>
                        <div style="font-size: 0.78rem; color: var(--text-secondary); margin-top: 4px;">
                            Staff Operations Portal
                        </div>
                    </div>

                    <nav class="staff-nav">
                        <a href="${CanteenApp.url('/staff/dashboard.html')}" class="${activeKey === 'dashboard' ? 'active' : ''}">
                            Dashboard & Reports
                        </a>
                        <a href="${CanteenApp.url('/staff/orders.html')}" class="${activeKey === 'orders' ? 'active' : ''}">
                            Incoming Orders
                        </a>
                        <a href="${CanteenApp.url('/staff/pickup-queue.html')}" class="${activeKey === 'queue' ? 'active' : ''}">
                            Pickup Queue
                        </a>
                        <a href="${CanteenApp.url('/staff/menu-management.html')}" class="${activeKey === 'menu' ? 'active' : ''}">
                            Menu Management
                        </a>
                    </nav>

                    <div class="staff-sidebar-footer">
                        <div style="font-size: 0.85rem; font-weight: 600;">
                            ${CanteenApp.escapeHtml(user.fullName)}
                        </div>
                        <a href="${CanteenApp.url('/index.html')}" class="btn btn-secondary btn-sm">Student View</a>
                        <button type="button" id="staff-logout-btn" class="btn btn-danger btn-sm">Logout</button>
                    </div>
                </aside>
            `;
            document.getElementById('staff-logout-btn').addEventListener('click', CanteenApp.logout);
        }
        return user;
    }

    function nextActionButton(order) {
        if (order.orderStatus === 'RECEIVED') {
            return `<button type="button" class="btn btn-primary btn-sm status-action-btn" data-id="${order.orderId}" data-next="PREPARING">Start Preparing</button>`;
        }
        if (order.orderStatus === 'PREPARING') {
            return `<button type="button" class="btn btn-blue btn-sm status-action-btn" data-id="${order.orderId}" data-next="READY">Mark Ready</button>`;
        }
        if (order.orderStatus === 'READY') {
            return `<button type="button" class="btn btn-primary btn-sm status-action-btn" data-id="${order.orderId}" data-next="COLLECTED">Mark Collected</button>`;
        }
        return '';
    }

    async function openStaffOrderModal(orderId) {
        const modal = document.getElementById('staff-order-modal');
        const body = document.getElementById('staff-order-modal-body');
        if (!modal || !body) return;

        body.innerHTML = '<div class="loading-state">Loading order details...</div>';
        modal.classList.add('open');

        try {
            const res = await CanteenApp.apiFetch('/api/staff/orders/' + orderId, { method: 'GET' });
            const o = res.data;
            const rows = (o.items || []).map(i => `
                <tr>
                    <td>${CanteenApp.escapeHtml(i.itemName)}</td>
                    <td>${i.quantity}</td>
                    <td>${CanteenApp.formatCurrency(i.unitPrice)}</td>
                    <td style="text-align: right; font-weight: 600;">${CanteenApp.formatCurrency(i.subtotal)}</td>
                </tr>
            `).join('');

            body.innerHTML = `
                <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px;">
                    <div>
                        <div style="font-size: 0.82rem; color: var(--text-secondary);">Order Token</div>
                        <div style="font-size: 1.4rem; font-weight: 800; color: var(--accent-teal-dark);">
                            ${CanteenApp.escapeHtml(o.orderCode)}
                        </div>
                    </div>
                    ${CanteenApp.statusBadgeHtml(o.orderStatus)}
                </div>
                <div style="font-size: 0.9rem; color: var(--text-secondary); margin-bottom: 14px;">
                    Student: <strong style="color: var(--text-primary);">${CanteenApp.escapeHtml(o.studentName)}</strong>
                    ${o.studentRegistrationNumber ? ' (' + CanteenApp.escapeHtml(o.studentRegistrationNumber) + ')' : ''}
                    <br>Ordered: ${CanteenApp.formatDateTime(o.orderDate)} &bull;
                    Payment: Pay at Counter (${CanteenApp.escapeHtml(o.paymentStatus)})
                </div>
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
                        <tbody>${rows}</tbody>
                    </table>
                </div>
                <div class="summary-total" style="margin-top: 14px;">
                    <span>Total Bill</span>
                    <span>${CanteenApp.formatCurrency(o.totalAmount)}</span>
                </div>
            `;
        } catch (err) {
            body.innerHTML = `<div class="alert alert-error">${CanteenApp.escapeHtml(err.message)}</div>`;
        }
    }

    function wireModalClose(modalId, closeBtnId) {
        const modal = document.getElementById(modalId);
        const btn = document.getElementById(closeBtnId);
        if (btn && modal) {
            btn.addEventListener('click', () => modal.classList.remove('open'));
            modal.addEventListener('click', (e) => {
                if (e.target === modal) modal.classList.remove('open');
            });
        }
    }

    // ----------------------------------------------------------------------
    // 1. Staff Dashboard & Daily Reports
    // ----------------------------------------------------------------------
    async function initDashboard() {
        const user = await initStaffShell('dashboard');
        if (!user) return;
        wireModalClose('staff-order-modal', 'close-staff-order-modal');

        const refreshBtn = document.getElementById('refresh-dashboard-btn');
        if (refreshBtn) {
            refreshBtn.addEventListener('click', loadDashboardData);
        }
        await loadDashboardData();
    }

    async function loadDashboardData() {
        const statsMount = document.getElementById('dashboard-stats');
        const popularMount = document.getElementById('popular-items-report');
        const incomingMount = document.getElementById('dashboard-incoming-orders');

        try {
            const [dashRes, ordersRes] = await Promise.all([
                CanteenApp.apiFetch('/api/staff/dashboard', { method: 'GET' }),
                CanteenApp.apiFetch('/api/staff/orders?status=RECEIVED', { method: 'GET' })
            ]);

            const d = dashRes.data || {};
            statsMount.innerHTML = `
                <div class="stat-card">
                    <div class="stat-label">Total Orders Today</div>
                    <div class="stat-value">${d.totalOrdersToday ?? 0}</div>
                </div>
                <div class="stat-card highlight">
                    <div class="stat-label">New Orders (Received)</div>
                    <div class="stat-value">${d.newOrders ?? 0}</div>
                </div>
                <div class="stat-card">
                    <div class="stat-label">Being Prepared</div>
                    <div class="stat-value">${d.preparingOrders ?? 0}</div>
                </div>
                <div class="stat-card highlight">
                    <div class="stat-label">Ready for Pickup</div>
                    <div class="stat-value">${d.readyOrders ?? 0}</div>
                </div>
                <div class="stat-card">
                    <div class="stat-label">Completed Orders</div>
                    <div class="stat-value">${d.completedOrders ?? 0}</div>
                </div>
                <div class="stat-card highlight">
                    <div class="stat-label">Total Sales Today</div>
                    <div class="stat-value">${CanteenApp.formatCurrency(d.totalSalesToday || 0)}</div>
                </div>
            `;

            const dailySummaryBox = document.getElementById('daily-summary-breakdown');
            if (dailySummaryBox) {
                dailySummaryBox.innerHTML = `
                    <div class="summary-row"><span>Total Orders Today</span><strong>${d.totalOrdersToday ?? 0}</strong></div>
                    <div class="summary-row"><span>Completed (Collected)</span><strong>${d.completedOrders ?? 0}</strong></div>
                    <div class="summary-row"><span>Cancelled Orders</span><strong>${d.cancelledOrders ?? 0}</strong></div>
                    <div class="summary-total"><span>Total Completed Sales</span><span>${CanteenApp.formatCurrency(d.totalSalesToday || 0)}</span></div>
                `;
            }

            const topItems = d.popularItemsToday || [];
            if (topItems.length === 0) {
                popularMount.innerHTML = '<div class="empty-state">No orders recorded today yet.</div>';
            } else {
                popularMount.innerHTML = `
                    <div class="table-wrap">
                        <table class="data-table">
                            <thead>
                                <tr>
                                    <th>Food Item</th>
                                    <th>Qty Ordered</th>
                                    <th style="text-align: right;">Order Value</th>
                                </tr>
                            </thead>
                            <tbody>
                                ${topItems.map(row => `
                                    <tr>
                                        <td><strong>${CanteenApp.escapeHtml(row.itemName)}</strong></td>
                                        <td>${row.totalQuantity}</td>
                                        <td style="text-align: right;">${CanteenApp.formatCurrency(row.totalRevenue)}</td>
                                    </tr>
                                `).join('')}
                            </tbody>
                        </table>
                    </div>
                `;
            }

            const incoming = ordersRes.data || [];
            if (incoming.length === 0) {
                incomingMount.innerHTML = '<div class="empty-state">No pending RECEIVED orders in queue.</div>';
            } else {
                incomingMount.innerHTML = renderOrdersTable(incoming);
                wireOrderTableActions(incomingMount, loadDashboardData);
            }
        } catch (err) {
            statsMount.innerHTML = `<div class="alert alert-error">${CanteenApp.escapeHtml(err.message)}</div>`;
        }
    }

    // ----------------------------------------------------------------------
    // 2. Staff Incoming Orders Management
    // ----------------------------------------------------------------------
    let currentOrderFilter = '';

    async function initOrders() {
        const user = await initStaffShell('orders');
        if (!user) return;
        wireModalClose('staff-order-modal', 'close-staff-order-modal');

        document.querySelectorAll('#order-filter-pills .category-pill').forEach(btn => {
            btn.addEventListener('click', () => {
                document.querySelectorAll('#order-filter-pills .category-pill').forEach(b => b.classList.remove('active'));
                btn.classList.add('active');
                currentOrderFilter = btn.getAttribute('data-status') || '';
                loadOrdersList();
            });
        });

        const refreshBtn = document.getElementById('refresh-orders-btn');
        if (refreshBtn) refreshBtn.addEventListener('click', loadOrdersList);

        await loadOrdersList();
    }

    async function loadOrdersList() {
        const mount = document.getElementById('staff-orders-table');
        mount.innerHTML = '<div class="loading-state">Loading orders...</div>';
        const qs = currentOrderFilter ? '?status=' + encodeURIComponent(currentOrderFilter) : '';
        try {
            const res = await CanteenApp.apiFetch('/api/staff/orders' + qs, { method: 'GET' });
            const orders = res.data || [];
            if (orders.length === 0) {
                mount.innerHTML = '<div class="empty-state">No orders found for this filter.</div>';
                return;
            }
            mount.innerHTML = renderOrdersTable(orders);
            wireOrderTableActions(mount, loadOrdersList);
        } catch (err) {
            mount.innerHTML = `<div class="alert alert-error">${CanteenApp.escapeHtml(err.message)}</div>`;
        }
    }

    function renderOrdersTable(orders) {
        return `
            <div class="table-wrap">
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>Token</th>
                            <th>Student</th>
                            <th>Placed At</th>
                            <th>Items</th>
                            <th>Total</th>
                            <th>Status</th>
                            <th>Actions</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${orders.map(o => `
                            <tr>
                                <td><strong>${CanteenApp.escapeHtml(o.orderCode)}</strong></td>
                                <td>
                                    ${CanteenApp.escapeHtml(o.studentName)}
                                    ${o.studentRegistrationNumber ? `<div style="font-size:0.78rem;color:var(--text-secondary);">${CanteenApp.escapeHtml(o.studentRegistrationNumber)}</div>` : ''}
                                </td>
                                <td>${CanteenApp.formatDateTime(o.orderDate)}</td>
                                <td>${o.itemCount}</td>
                                <td><strong>${CanteenApp.formatCurrency(o.totalAmount)}</strong></td>
                                <td>${CanteenApp.statusBadgeHtml(o.orderStatus)}</td>
                                <td>
                                    <div style="display: flex; gap: 8px; flex-wrap: wrap;">
                                        <button type="button" class="btn btn-secondary btn-sm view-order-btn" data-id="${o.orderId}">Details</button>
                                        ${nextActionButton(o)}
                                    </div>
                                </td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            </div>
        `;
    }

    function wireOrderTableActions(container, reloadFn) {
        container.querySelectorAll('.view-order-btn').forEach(btn => {
            btn.addEventListener('click', () => openStaffOrderModal(Number(btn.getAttribute('data-id'))));
        });
        container.querySelectorAll('.status-action-btn').forEach(btn => {
            btn.addEventListener('click', async () => {
                const id = Number(btn.getAttribute('data-id'));
                const nextStatus = btn.getAttribute('data-next');
                btn.disabled = true;
                try {
                    await CanteenApp.apiFetch(`/api/staff/orders/${id}/status`, {
                        method: 'PUT',
                        body: JSON.stringify({ orderStatus: nextStatus })
                    });
                    CanteenApp.showToast(`Order updated to ${nextStatus}`);
                    await reloadFn();
                } catch (err) {
                    CanteenApp.showToast(err.message, true);
                    btn.disabled = false;
                }
            });
        });
    }

    // ----------------------------------------------------------------------
    // 3. Pickup Queue Board
    // ----------------------------------------------------------------------
    async function initPickupQueue() {
        const user = await initStaffShell('queue');
        if (!user) return;
        wireModalClose('staff-order-modal', 'close-staff-order-modal');

        const refreshBtn = document.getElementById('refresh-queue-btn');
        if (refreshBtn) refreshBtn.addEventListener('click', loadPickupQueue);
        await loadPickupQueue();
    }

    async function loadPickupQueue() {
        const board = document.getElementById('pickup-queue-board');
        board.innerHTML = '<div class="loading-state" style="grid-column: 1 / -1;">Loading live pickup queue...</div>';
        try {
            const res = await CanteenApp.apiFetch('/api/staff/orders?queue=active', { method: 'GET' });
            const orders = res.data || [];

            const groups = {
                RECEIVED: orders.filter(o => o.orderStatus === 'RECEIVED'),
                PREPARING: orders.filter(o => o.orderStatus === 'PREPARING'),
                READY: orders.filter(o => o.orderStatus === 'READY')
            };

            const colDefs = [
                { key: 'RECEIVED', title: 'New Orders (Received)' },
                { key: 'PREPARING', title: 'Preparing in Kitchen' },
                { key: 'READY', title: 'Ready for Pickup' }
            ];

            board.innerHTML = colDefs.map(col => {
                const list = groups[col.key];
                return `
                    <section class="queue-column">
                        <div class="queue-column-header">
                            <h2 style="font-size: 1.05rem;">${col.title}</h2>
                            <span class="cart-badge">${list.length}</span>
                        </div>
                        ${list.length === 0
                            ? '<div class="empty-state" style="padding: 20px;">No orders in this stage</div>'
                            : list.map(o => `
                                <div class="queue-card">
                                    <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px;">
                                        <span class="queue-card-token">${CanteenApp.escapeHtml(o.orderCode)}</span>
                                        ${CanteenApp.statusBadgeHtml(o.orderStatus)}
                                    </div>
                                    <div style="font-size: 0.9rem; font-weight: 600;">${CanteenApp.escapeHtml(o.studentName)}</div>
                                    <div style="font-size: 0.82rem; color: var(--text-secondary); margin-bottom: 10px;">
                                        ${o.itemCount} item(s) &bull; ${CanteenApp.formatCurrency(o.totalAmount)}<br>
                                        ${CanteenApp.formatDateTime(o.orderDate)}
                                    </div>
                                    <div style="display: flex; gap: 8px; flex-wrap: wrap;">
                                        <button type="button" class="btn btn-secondary btn-sm view-order-btn" data-id="${o.orderId}">Details</button>
                                        ${nextActionButton(o)}
                                    </div>
                                </div>
                            `).join('')}
                    </section>
                `;
            }).join('');

            wireOrderTableActions(board, loadPickupQueue);
        } catch (err) {
            board.innerHTML = `<div class="alert alert-error" style="grid-column: 1 / -1;">${CanteenApp.escapeHtml(err.message)}</div>`;
        }
    }

    // ----------------------------------------------------------------------
    // 4. Menu & Category Management
    // ----------------------------------------------------------------------
    let cachedCategories = [];
    let cachedItems = [];

    async function initMenuManagement() {
        const user = await initStaffShell('menu');
        if (!user) return;

        wireModalClose('food-modal', 'close-food-modal');
        wireModalClose('category-modal', 'close-category-modal');

        document.getElementById('open-add-food-btn').addEventListener('click', () => openFoodModal(null));
        document.getElementById('open-add-category-btn').addEventListener('click', () => openCategoryModal(null));
        document.getElementById('food-form').addEventListener('submit', handleSaveFoodItem);
        document.getElementById('category-form').addEventListener('submit', handleSaveCategory);

        await loadCategoriesAndItems();
    }

    async function loadCategoriesAndItems() {
        try {
            const [catRes, menuRes] = await Promise.all([
                CanteenApp.apiFetch('/api/staff/categories', { method: 'GET' }),
                CanteenApp.apiFetch('/api/staff/menu', { method: 'GET' })
            ]);
            cachedCategories = catRes.data || [];
            cachedItems = menuRes.data || [];

            renderCategorySelect();
            renderCategoriesTable();
            renderMenuItemsTable();
        } catch (err) {
            document.getElementById('staff-menu-table').innerHTML =
                `<div class="alert alert-error">${CanteenApp.escapeHtml(err.message)}</div>`;
        }
    }

    function renderCategorySelect() {
        const select = document.getElementById('food-category-id');
        if (!select) return;
        select.innerHTML = cachedCategories.map(c =>
            `<option value="${c.categoryId}">${CanteenApp.escapeHtml(c.categoryName)}</option>`
        ).join('');
    }

    function renderCategoriesTable() {
        const mount = document.getElementById('staff-categories-table');
        if (cachedCategories.length === 0) {
            mount.innerHTML = '<div class="empty-state">No categories created yet.</div>';
            return;
        }
        mount.innerHTML = `
            <div class="table-wrap">
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>Category Name</th>
                            <th>Description</th>
                            <th>Actions</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${cachedCategories.map(c => `
                            <tr>
                                <td><strong>${CanteenApp.escapeHtml(c.categoryName)}</strong></td>
                                <td>${CanteenApp.escapeHtml(c.description || '-')}</td>
                                <td>
                                    <div style="display: flex; gap: 8px;">
                                        <button type="button" class="btn btn-secondary btn-sm edit-cat-btn" data-id="${c.categoryId}">Edit</button>
                                        <button type="button" class="btn btn-danger btn-sm del-cat-btn" data-id="${c.categoryId}">Delete</button>
                                    </div>
                                </td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            </div>
        `;

        mount.querySelectorAll('.edit-cat-btn').forEach(btn => {
            btn.addEventListener('click', () => {
                const cat = cachedCategories.find(c => c.categoryId === Number(btn.getAttribute('data-id')));
                openCategoryModal(cat);
            });
        });

        mount.querySelectorAll('.del-cat-btn').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (!confirm('Delete this category?')) return;
                const id = Number(btn.getAttribute('data-id'));
                try {
                    await CanteenApp.apiFetch('/api/staff/categories/' + id, { method: 'DELETE' });
                    CanteenApp.showToast('Category deleted.');
                    await loadCategoriesAndItems();
                } catch (err) {
                    CanteenApp.showToast(err.message, true);
                }
            });
        });
    }

    function renderMenuItemsTable() {
        const mount = document.getElementById('staff-menu-table');
        if (cachedItems.length === 0) {
            mount.innerHTML = '<div class="empty-state">No menu items yet. Click "Add Food Item" to create one.</div>';
            return;
        }
        mount.innerHTML = `
            <div class="table-wrap">
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>Item</th>
                            <th>Category</th>
                            <th>Price</th>
                            <th>Availability</th>
                            <th>Actions</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${cachedItems.map(item => {
                            const isAvail = item.availabilityStatus === 'AVAILABLE';
                            return `
                                <tr>
                                    <td>
                                        <div style="display: flex; align-items: center; gap: 10px;">
                                            <img src="${CanteenApp.url('/' + CanteenApp.escapeHtml(item.imagePath))}"
                                                 alt="${CanteenApp.escapeHtml(item.itemName)}"
                                                 style="width: 48px; height: 36px; border-radius: 6px; object-fit: cover;">
                                            <div>
                                                <strong>${CanteenApp.escapeHtml(item.itemName)}</strong>
                                                ${item.popular ? '<span class="category-tag" style="margin-left:6px;">Popular</span>' : ''}
                                                <div style="font-size: 0.8rem; color: var(--text-secondary);">
                                                    ${CanteenApp.escapeHtml(item.description || '')}
                                                </div>
                                            </div>
                                        </div>
                                    </td>
                                    <td>${CanteenApp.escapeHtml(item.categoryName)}</td>
                                    <td><strong>${CanteenApp.formatCurrency(item.price)}</strong></td>
                                    <td>
                                        <span class="availability-tag ${isAvail ? 'available' : 'unavailable'}">
                                            ${CanteenApp.escapeHtml(item.availabilityStatus)}
                                        </span>
                                    </td>
                                    <td>
                                        <div style="display: flex; gap: 8px; flex-wrap: wrap;">
                                            <button type="button" class="btn btn-secondary btn-sm toggle-avail-btn"
                                                    data-id="${item.itemId}"
                                                    data-next="${isAvail ? 'UNAVAILABLE' : 'AVAILABLE'}">
                                                ${isAvail ? 'Mark Unavailable' : 'Mark Available'}
                                            </button>
                                            <button type="button" class="btn btn-blue btn-sm edit-food-btn" data-id="${item.itemId}">Edit</button>
                                            <button type="button" class="btn btn-danger btn-sm del-food-btn" data-id="${item.itemId}">Delete</button>
                                        </div>
                                    </td>
                                </tr>
                            `;
                        }).join('')}
                    </tbody>
                </table>
            </div>
        `;

        mount.querySelectorAll('.toggle-avail-btn').forEach(btn => {
            btn.addEventListener('click', async () => {
                const id = Number(btn.getAttribute('data-id'));
                const next = btn.getAttribute('data-next');
                try {
                    await CanteenApp.apiFetch('/api/staff/menu/' + id, {
                        method: 'PUT',
                        body: JSON.stringify({ availabilityOnly: true, availabilityStatus: next })
                    });
                    CanteenApp.showToast(`Item marked ${next}`);
                    await loadCategoriesAndItems();
                } catch (err) {
                    CanteenApp.showToast(err.message, true);
                }
            });
        });

        mount.querySelectorAll('.edit-food-btn').forEach(btn => {
            btn.addEventListener('click', () => {
                const item = cachedItems.find(i => i.itemId === Number(btn.getAttribute('data-id')));
                openFoodModal(item);
            });
        });

        mount.querySelectorAll('.del-food-btn').forEach(btn => {
            btn.addEventListener('click', async () => {
                if (!confirm('Delete this food item permanently?')) return;
                const id = Number(btn.getAttribute('data-id'));
                try {
                    await CanteenApp.apiFetch('/api/staff/menu/' + id, { method: 'DELETE' });
                    CanteenApp.showToast('Food item deleted.');
                    await loadCategoriesAndItems();
                } catch (err) {
                    CanteenApp.showToast(err.message, true);
                }
            });
        });
    }

    function openFoodModal(item) {
        document.getElementById('food-modal-title').textContent = item ? 'Edit Food Item' : 'Add New Food Item';
        document.getElementById('food-id').value = item ? item.itemId : '';
        document.getElementById('food-name').value = item ? item.itemName : '';
        document.getElementById('food-desc').value = item ? (item.description || '') : '';
        if (item) {
            document.getElementById('food-category-id').value = String(item.categoryId);
        }
        document.getElementById('food-price').value = item ? item.price : '';
        document.getElementById('food-image').value = item ? item.imagePath : 'assets/images/default-food.svg';
        document.getElementById('food-availability').value = item ? item.availabilityStatus : 'AVAILABLE';
        document.getElementById('food-popular').checked = item ? Boolean(item.popular) : false;
        document.getElementById('food-modal').classList.add('open');
    }

    async function handleSaveFoodItem(e) {
        e.preventDefault();
        const id = document.getElementById('food-id').value;
        const payload = {
            itemName: document.getElementById('food-name').value.trim(),
            description: document.getElementById('food-desc').value.trim(),
            categoryId: Number(document.getElementById('food-category-id').value),
            price: Number(document.getElementById('food-price').value),
            imagePath: document.getElementById('food-image').value.trim(),
            availabilityStatus: document.getElementById('food-availability').value,
            popular: document.getElementById('food-popular').checked
        };

        try {
            if (id) {
                await CanteenApp.apiFetch('/api/staff/menu/' + id, { method: 'PUT', body: JSON.stringify(payload) });
                CanteenApp.showToast('Food item updated.');
            } else {
                await CanteenApp.apiFetch('/api/staff/menu', { method: 'POST', body: JSON.stringify(payload) });
                CanteenApp.showToast('Food item added.');
            }
            document.getElementById('food-modal').classList.remove('open');
            await loadCategoriesAndItems();
        } catch (err) {
            CanteenApp.showToast(err.message, true);
        }
    }

    function openCategoryModal(category) {
        document.getElementById('category-modal-title').textContent = category ? 'Edit Category' : 'Add Category';
        document.getElementById('category-id').value = category ? category.categoryId : '';
        document.getElementById('category-name').value = category ? category.categoryName : '';
        document.getElementById('category-desc').value = category ? (category.description || '') : '';
        document.getElementById('category-modal').classList.add('open');
    }

    async function handleSaveCategory(e) {
        e.preventDefault();
        const id = document.getElementById('category-id').value;
        const payload = {
            categoryName: document.getElementById('category-name').value.trim(),
            description: document.getElementById('category-desc').value.trim()
        };

        try {
            if (id) {
                await CanteenApp.apiFetch('/api/staff/categories/' + id, { method: 'PUT', body: JSON.stringify(payload) });
                CanteenApp.showToast('Category updated.');
            } else {
                await CanteenApp.apiFetch('/api/staff/categories', { method: 'POST', body: JSON.stringify(payload) });
                CanteenApp.showToast('Category added.');
            }
            document.getElementById('category-modal').classList.remove('open');
            await loadCategoriesAndItems();
        } catch (err) {
            CanteenApp.showToast(err.message, true);
        }
    }

    return {
        initDashboard,
        initOrders,
        initPickupQueue,
        initMenuManagement
    };
})();
