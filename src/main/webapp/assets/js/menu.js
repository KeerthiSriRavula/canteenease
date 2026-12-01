/* ==========================================================================
   CanteenEase - Student Menu Page (Search & Category Filter)
   ========================================================================== */

document.addEventListener('DOMContentLoaded', async () => {
    await CanteenApp.initNavbar('menu');

    const params = new URLSearchParams(window.location.search);
    let selectedCategoryId = params.get('categoryId') ? Number(params.get('categoryId')) : null;
    let searchTerm = '';

    const searchInput = document.getElementById('menu-search-input');
    const clearSearchBtn = document.getElementById('menu-clear-btn');

    await renderCategoryFilter();
    await loadMenu();

    let debounceTimer;
    searchInput.addEventListener('input', () => {
        clearTimeout(debounceTimer);
        debounceTimer = setTimeout(() => {
            searchTerm = searchInput.value.trim();
            loadMenu();
        }, 220);
    });

    clearSearchBtn.addEventListener('click', () => {
        searchInput.value = '';
        searchTerm = '';
        selectedCategoryId = null;
        updateActivePill();
        loadMenu();
    });

    async function renderCategoryFilter() {
        const strip = document.getElementById('menu-category-strip');
        try {
            const res = await CanteenApp.apiFetch('/api/categories', { method: 'GET' });
            const categories = res.data || [];
            const pills = [
                `<button type="button" class="category-pill ${!selectedCategoryId ? 'active' : ''}" data-cat="">All Items</button>`,
                ...categories.map(c => `
                    <button type="button" class="category-pill ${selectedCategoryId === c.categoryId ? 'active' : ''}"
                            data-cat="${c.categoryId}">
                        ${CanteenApp.escapeHtml(c.categoryName)}
                    </button>
                `)
            ];
            strip.innerHTML = pills.join('');

            strip.querySelectorAll('.category-pill').forEach(btn => {
                btn.addEventListener('click', () => {
                    const val = btn.getAttribute('data-cat');
                    selectedCategoryId = val ? Number(val) : null;
                    updateActivePill();
                    loadMenu();
                });
            });
        } catch (err) {
            strip.innerHTML = `<div class="alert alert-error">${CanteenApp.escapeHtml(err.message)}</div>`;
        }
    }

    function updateActivePill() {
        document.querySelectorAll('#menu-category-strip .category-pill').forEach(btn => {
            const val = btn.getAttribute('data-cat');
            const isMatch = (!val && !selectedCategoryId) || (Number(val) === selectedCategoryId);
            btn.classList.toggle('active', isMatch);
        });
    }

    async function loadMenu() {
        const grid = document.getElementById('menu-grid');
        grid.innerHTML = '<div class="loading-state">Loading fresh canteen menu...</div>';

        const query = new URLSearchParams();
        if (selectedCategoryId) query.set('categoryId', String(selectedCategoryId));
        if (searchTerm) query.set('search', searchTerm);

        const qs = query.toString();
        try {
            const res = await CanteenApp.apiFetch('/api/menu' + (qs ? '?' + qs : ''), { method: 'GET' });
            const items = res.data || [];
            if (items.length === 0) {
                grid.innerHTML = `
                    <div class="empty-state" style="grid-column: 1 / -1;">
                        <p>No available food items matched your filter.</p>
                    </div>`;
                return;
            }

            grid.innerHTML = items.map(item => `
                <article class="food-card">
                    <img class="food-card-img" src="${CanteenApp.url('/' + CanteenApp.escapeHtml(item.imagePath))}"
                         alt="${CanteenApp.escapeHtml(item.itemName)}">
                    <div class="food-card-body">
                        <div class="food-card-meta">
                            <span class="category-tag">${CanteenApp.escapeHtml(item.categoryName)}</span>
                            <span class="availability-tag available">Available</span>
                        </div>
                        <h3 class="food-card-title">${CanteenApp.escapeHtml(item.itemName)}</h3>
                        <p class="food-card-desc">${CanteenApp.escapeHtml(item.description || '')}</p>
                        <div class="food-card-footer">
                            <span class="price-tag">${CanteenApp.formatCurrency(item.price)}</span>
                            <button type="button" class="btn btn-primary btn-sm add-to-cart-btn" data-id="${item.itemId}">
                                Add to Cart
                            </button>
                        </div>
                    </div>
                </article>
            `).join('');

            grid.querySelectorAll('.add-to-cart-btn').forEach(btn => {
                btn.addEventListener('click', () => {
                    const id = Number(btn.getAttribute('data-id'));
                    const item = items.find(i => i.itemId === id);
                    if (item) {
                        CanteenApp.Cart.addItem(item, 1);
                    }
                });
            });
        } catch (err) {
            grid.innerHTML = `<div class="alert alert-error" style="grid-column: 1 / -1;">${CanteenApp.escapeHtml(err.message)}</div>`;
        }
    }
});
