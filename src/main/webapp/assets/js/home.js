/* ==========================================================================
   CanteenEase - Home Page Script
   ========================================================================== */

document.addEventListener('DOMContentLoaded', async () => {
    await CanteenApp.initNavbar('home');
    loadCategories();
    loadPopularItems();
});

async function loadCategories() {
    const container = document.getElementById('home-categories');
    if (!container) return;
    try {
        const res = await CanteenApp.apiFetch('/api/categories', { method: 'GET' });
        const categories = res.data || [];
        if (categories.length === 0) {
            container.innerHTML = '<div class="empty-state">No categories available right now.</div>';
            return;
        }
        container.innerHTML = categories.map(cat => `
            <a class="category-pill" href="${CanteenApp.url('/menu.html?categoryId=' + cat.categoryId)}">
                ${CanteenApp.escapeHtml(cat.categoryName)}
            </a>
        `).join('');
    } catch (err) {
        container.innerHTML = `<div class="alert alert-error">${CanteenApp.escapeHtml(err.message)}</div>`;
    }
}

async function loadPopularItems() {
    const grid = document.getElementById('home-popular-grid');
    if (!grid) return;
    try {
        const res = await CanteenApp.apiFetch('/api/menu?popular=true', { method: 'GET' });
        const items = res.data || [];
        if (items.length === 0) {
            grid.innerHTML = '<div class="empty-state">No popular food items available right now.</div>';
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
                        <button class="btn btn-primary btn-sm add-cart-btn" data-id="${item.itemId}">
                            Add to Cart
                        </button>
                    </div>
                </div>
            </article>
        `).join('');

        grid.querySelectorAll('.add-cart-btn').forEach(btn => {
            btn.addEventListener('click', () => {
                const id = Number(btn.getAttribute('data-id'));
                const found = items.find(i => i.itemId === id);
                if (found) {
                    CanteenApp.Cart.addItem(found, 1);
                }
            });
        });
    } catch (err) {
        grid.innerHTML = `<div class="alert alert-error">${CanteenApp.escapeHtml(err.message)}</div>`;
    }
}
