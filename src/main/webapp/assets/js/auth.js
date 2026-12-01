/* ==========================================================================
   CanteenEase - Login & Student Registration Page Logic
   ========================================================================== */

document.addEventListener('DOMContentLoaded', async () => {
    const loginForm = document.getElementById('login-form');
    const registerForm = document.getElementById('register-form');
    const alertBox = document.getElementById('auth-alert');

    const currentUser = await CanteenApp.initNavbar(loginForm ? 'login' : 'register');
    if (currentUser) {
        redirectByRole(currentUser);
        return;
    }

    const params = new URLSearchParams(window.location.search);
    if (params.get('redirect') === 'checkout' && alertBox) {
        showAlert('Please log in with your student account to place your order.', 'info');
    } else if (params.get('redirect') === 'staff' && alertBox) {
        showAlert('Please log in with an authorized canteen staff account.', 'info');
    }

    if (loginForm) {
        loginForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            clearAlert();
            const submitBtn = document.getElementById('login-submit-btn');
            submitBtn.disabled = true;
            submitBtn.textContent = 'Signing in...';

            try {
                const res = await CanteenApp.apiFetch('/api/auth/login', {
                    method: 'POST',
                    body: JSON.stringify({
                        email: document.getElementById('email').value.trim(),
                        password: document.getElementById('password').value
                    })
                });
                redirectByRole(res.data);
            } catch (err) {
                showAlert(err.message, 'error');
                submitBtn.disabled = false;
                submitBtn.textContent = 'Sign In';
            }
        });
    }

    if (registerForm) {
        registerForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            clearAlert();

            const password = document.getElementById('password').value;
            const confirmPassword = document.getElementById('confirmPassword').value;
            if (password !== confirmPassword) {
                showAlert('Passwords do not match.', 'error');
                return;
            }

            const submitBtn = document.getElementById('register-submit-btn');
            submitBtn.disabled = true;
            submitBtn.textContent = 'Creating account...';

            try {
                await CanteenApp.apiFetch('/api/auth/register', {
                    method: 'POST',
                    body: JSON.stringify({
                        fullName: document.getElementById('fullName').value.trim(),
                        email: document.getElementById('email').value.trim(),
                        studentRegistrationNumber: document.getElementById('regNumber').value.trim(),
                        department: document.getElementById('department').value.trim(),
                        password
                    })
                });
                window.location.href = CanteenApp.url('/menu.html');
            } catch (err) {
                showAlert(err.message, 'error');
                submitBtn.disabled = false;
                submitBtn.textContent = 'Create Student Account';
            }
        });
    }

    function redirectByRole(user) {
        if (user.role === 'STAFF') {
            window.location.href = CanteenApp.url('/staff/dashboard.html');
            return;
        }
        if (params.get('redirect') === 'checkout') {
            window.location.href = CanteenApp.url('/checkout.html');
            return;
        }
        window.location.href = CanteenApp.url('/menu.html');
    }

    function showAlert(msg, type) {
        if (!alertBox) return;
        alertBox.className = 'alert alert-' + type;
        alertBox.textContent = msg;
        alertBox.style.display = 'block';
    }

    function clearAlert() {
        if (!alertBox) return;
        alertBox.style.display = 'none';
    }
});
