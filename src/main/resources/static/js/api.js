/**
 * Shared REST API client, session helpers, and UI formatters for Online Banking System.
 */
const AuthSession = {
    save(authData) {
        localStorage.setItem('obs_token', authData.token);
        localStorage.setItem('obs_user', JSON.stringify({
            userId: authData.userId,
            fullName: authData.fullName,
            email: authData.email,
            role: authData.role,
            primaryAccountNumber: authData.primaryAccountNumber
        }));
    },
    getToken() {
        return localStorage.getItem('obs_token');
    },
    getUser() {
        const raw = localStorage.getItem('obs_user');
        return raw ? JSON.parse(raw) : null;
    },
    clear() {
        localStorage.removeItem('obs_token');
        localStorage.removeItem('obs_user');
    },
    logout() {
        this.clear();
        window.location.href = '/login.html';
    },
    requireRole(expectedRole) {
        const token = this.getToken();
        const user = this.getUser();
        if (!token || !user) {
            window.location.href = '/login.html';
            return null;
        }
        if (expectedRole && user.role !== expectedRole) {
            window.location.href = user.role === 'ADMIN' ? '/admin-dashboard.html' : '/dashboard.html';
            return null;
        }
        return user;
    }
};

async function apiFetch(url, options = {}) {
    const headers = Object.assign({ 'Content-Type': 'application/json' }, options.headers || {});
    const token = AuthSession.getToken();
    if (token) {
        headers['Authorization'] = `Bearer ${token}`;
    }

    const response = await fetch(url, Object.assign({}, options, { headers }));

    if (response.status === 401) {
        AuthSession.clear();
        window.location.href = '/login.html';
        throw new Error('Session expired. Please login again.');
    }

    const contentType = response.headers.get('content-type') || '';
    if (!contentType.includes('application/json')) {
        if (!response.ok) {
            throw new Error(`Request failed with status ${response.status}`);
        }
        return response;
    }

    const payload = await response.json();
    if (!response.ok || payload.success === false) {
        throw new Error(payload.message || `Error (${response.status})`);
    }
    return payload;
}

async function downloadProtectedFile(url, filename) {
    const token = AuthSession.getToken();
    const response = await fetch(url, {
        headers: token ? { 'Authorization': `Bearer ${token}` } : {}
    });

    if (!response.ok) {
        throw new Error('Unable to download file');
    }

    const blob = await response.blob();
    const objectUrl = window.URL.createObjectURL(blob);
    const anchor = document.createElement('a');
    anchor.href = objectUrl;
    anchor.download = filename;
    document.body.appendChild(anchor);
    anchor.click();
    anchor.remove();
    window.URL.revokeObjectURL(objectUrl);
}

function showToast(message, type = 'success') {
    let container = document.getElementById('toastContainer');
    if (!container) {
        container = document.createElement('div');
        container.id = 'toastContainer';
        container.className = 'toast-container-fixed';
        document.body.appendChild(container);
    }

    const alertType = type === 'error' ? 'danger' : type;
    const icon = type === 'error' ? 'bi-exclamation-triangle-fill' : 'bi-check-circle-fill';

    const el = document.createElement('div');
    el.className = `alert alert-${alertType} shadow-sm d-flex align-items-center justify-content-between fade show mb-2`;
    el.innerHTML = `
        <div><i class="bi ${icon} me-2"></i><span>${escapeHtml(message)}</span></div>
        <button type="button" class="btn-close ms-2" onclick="this.parentElement.remove()"></button>
    `;
    container.appendChild(el);
    setTimeout(() => el.remove(), 4500);
}

function formatCurrency(amount) {
    const num = Number(amount || 0);
    return new Intl.NumberFormat('en-IN', {
        style: 'currency',
        currency: 'INR',
        minimumFractionDigits: 2
    }).format(num);
}

function formatDateTime(isoString) {
    if (!isoString) return '-';
    const d = new Date(isoString);
    return d.toLocaleString('en-IN', {
        year: 'numeric', month: 'short', day: '2-digit',
        hour: '2-digit', minute: '2-digit'
    });
}

function renderStatusBadge(status) {
    const s = (status || '').toUpperCase();
    if (s === 'ACTIVE' || s === 'SUCCESS') {
        return `<span class="badge badge-active px-2 py-1 rounded-pill">${s}</span>`;
    }
    if (s === 'BLOCKED' || s === 'FAILED') {
        return `<span class="badge badge-blocked px-2 py-1 rounded-pill">${s}</span>`;
    }
    return `<span class="badge badge-closed px-2 py-1 rounded-pill">${s}</span>`;
}

function escapeHtml(text) {
    if (text === null || text === undefined) return '';
    return String(text)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}
