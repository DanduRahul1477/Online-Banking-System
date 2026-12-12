/**
 * Admin Banking Dashboard logic.
 */
let cachedCustomers = [];

document.addEventListener('DOMContentLoaded', () => {
    const user = AuthSession.requireRole('ADMIN');
    if (!user) return;

    document.getElementById('adminNavName').textContent = user.fullName;
    bindAdminNavigation();
    bindAdminEvents();
    refreshAllAdminData();
});

function bindAdminNavigation() {
    document.querySelectorAll('#adminSidebar .nav-link').forEach(link => {
        link.addEventListener('click', () => {
            switchAdminSection(link.dataset.section);
            document.getElementById('adminSidebar').classList.remove('show');
        });
    });

    const toggle = document.getElementById('adminSidebarToggle');
    if (toggle) {
        toggle.addEventListener('click', () => {
            document.getElementById('adminSidebar').classList.toggle('show');
        });
    }
}

function switchAdminSection(sectionId) {
    document.querySelectorAll('.admin-section').forEach(sec => sec.classList.add('d-none'));
    document.getElementById(sectionId).classList.remove('d-none');

    document.querySelectorAll('#adminSidebar .nav-link').forEach(link => {
        link.classList.toggle('active', link.dataset.section === sectionId);
    });
}

async function refreshAllAdminData() {
    try {
        await Promise.all([
            loadStats(),
            loadCustomers(),
            loadAdminAccounts(),
            loadAdminTransactions(),
            loadAdminReport()
        ]);
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function loadStats() {
    const res = await apiFetch('/api/admin/dashboard/stats');
    const s = res.data;

    document.getElementById('statTotalCustomers').textContent = s.totalCustomers;
    document.getElementById('statActiveCustomers').textContent = `${s.activeCustomers} active`;
    document.getElementById('statTotalAccounts').textContent = s.totalAccounts;
    document.getElementById('statAccountBreakdown').textContent = `${s.activeAccounts} active / ${s.blockedAccounts} blocked`;
    document.getElementById('statTotalBalance').textContent = formatCurrency(s.totalBankBalance);
    document.getElementById('statTotalTxCount').textContent = `${s.totalTransactions} total transactions`;
    document.getElementById('statTotalDeposits').textContent = `Deposits: ${formatCurrency(s.totalDeposits)}`;
    document.getElementById('statTotalWithdrawals').textContent = `Withdrawals: ${formatCurrency(s.totalWithdrawals)}`;
}

async function loadCustomers(search = '') {
    const url = '/api/admin/customers' + (search ? `?search=${encodeURIComponent(search)}` : '');
    const res = await apiFetch(url);
    cachedCustomers = res.data || [];

    const select = document.getElementById('createAccCustomerId');
    select.innerHTML = cachedCustomers.map(c =>
        `<option value="${c.id}">${escapeHtml(c.fullName)} (${escapeHtml(c.email)})</option>`
    ).join('') || '<option value="">No customers found</option>';

    const tbody = document.getElementById('adminCustomersBody');
    if (!cachedCustomers.length) {
        tbody.innerHTML = '<tr><td colspan="6" class="text-center text-muted py-4">No customers found.</td></tr>';
        return;
    }

    tbody.innerHTML = cachedCustomers.map(c => {
        const nextStatus = c.status === 'ACTIVE' ? 'BLOCKED' : 'ACTIVE';
        const toggleLabel = c.status === 'ACTIVE' ? 'Block' : 'Activate';
        const toggleBtnClass = c.status === 'ACTIVE' ? 'btn-outline-danger' : 'btn-outline-success';

        return `
            <tr>
                <td>#${c.id}</td>
                <td class="fw-semibold">${escapeHtml(c.fullName)}</td>
                <td>
                    <div>${escapeHtml(c.email)}</div>
                    <small class="text-muted">${escapeHtml(c.phone)}</small>
                </td>
                <td><span class="badge bg-light text-dark border">${c.accountCount} account(s)</span></td>
                <td>${renderStatusBadge(c.status)}</td>
                <td class="text-end">
                    <button class="btn btn-outline-primary btn-sm me-1" onclick="openEditCustomer(${c.id})">Edit</button>
                    <button class="btn ${toggleBtnClass} btn-sm" onclick="toggleCustomerStatus(${c.id}, '${nextStatus}')">${toggleLabel}</button>
                </td>
            </tr>
        `;
    }).join('');
}

function openEditCustomer(id) {
    const c = cachedCustomers.find(item => item.id === id);
    if (!c) return;
    document.getElementById('editCustId').value = c.id;
    document.getElementById('editCustName').value = c.fullName || '';
    document.getElementById('editCustPhone').value = c.phone || '';
    document.getElementById('editCustDob').value = c.dateOfBirth || '';
    document.getElementById('editCustAddress').value = c.address || '';
    new bootstrap.Modal(document.getElementById('editCustomerModal')).show();
}

async function toggleCustomerStatus(id, status) {
    try {
        await apiFetch(`/api/admin/customers/${id}/status`, {
            method: 'PATCH',
            body: JSON.stringify({ status })
        });
        showToast(`Customer status changed to ${status}`);
        await refreshAllAdminData();
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function loadAdminAccounts(search = '') {
    const url = '/api/admin/accounts' + (search ? `?search=${encodeURIComponent(search)}` : '');
    const res = await apiFetch(url);
    const accounts = res.data || [];

    const tbody = document.getElementById('adminAccountsBody');
    if (!accounts.length) {
        tbody.innerHTML = '<tr><td colspan="6" class="text-center text-muted py-4">No bank accounts found.</td></tr>';
        return;
    }

    tbody.innerHTML = accounts.map(a => {
        const isActive = a.status === 'ACTIVE';
        const nextStatus = isActive ? 'BLOCKED' : 'ACTIVE';
        const btnLabel = isActive ? 'Block' : 'Activate';
        const btnClass = isActive ? 'btn-outline-danger' : 'btn-outline-success';

        return `
            <tr>
                <td class="account-chip fw-semibold">${escapeHtml(a.accountNumber)}</td>
                <td>
                    <div>${escapeHtml(a.customerName)}</div>
                    <small class="text-muted">${escapeHtml(a.customerEmail)}</small>
                </td>
                <td><span class="badge bg-primary bg-opacity-10 text-primary">${escapeHtml(a.accountType)}</span></td>
                <td class="text-end fw-bold">${formatCurrency(a.balance)}</td>
                <td>${renderStatusBadge(a.status)}</td>
                <td class="text-end">
                    <button class="btn ${btnClass} btn-sm" onclick="toggleAccountStatus(${a.id}, '${nextStatus}')">${btnLabel}</button>
                </td>
            </tr>
        `;
    }).join('');
}

async function toggleAccountStatus(accountId, status) {
    try {
        await apiFetch(`/api/admin/accounts/${accountId}/status`, {
            method: 'PATCH',
            body: JSON.stringify({ status })
        });
        showToast(`Account status changed to ${status}`);
        await refreshAllAdminData();
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function loadAdminTransactions() {
    const type = document.getElementById('adminTxTypeFilter').value;
    const url = '/api/admin/transactions' + (type ? `?type=${encodeURIComponent(type)}` : '');
    const res = await apiFetch(url);
    const list = res.data || [];

    // Recent on overview
    const recentBody = document.getElementById('adminRecentTxBody');
    const recent = list.slice(0, 6);
    recentBody.innerHTML = recent.length
        ? recent.map(tx => `
            <tr>
                <td class="small">${formatDateTime(tx.createdAt)}</td>
                <td>${escapeHtml(tx.customerName)}</td>
                <td class="account-chip small">${escapeHtml(tx.accountNumber)}</td>
                <td><span class="badge bg-light text-dark border">${escapeHtml(tx.transactionType)}</span></td>
                <td class="text-end fw-bold">${formatCurrency(tx.amount)}</td>
                <td class="text-end">${formatCurrency(tx.balanceAfter)}</td>
            </tr>
        `).join('')
        : '<tr><td colspan="6" class="text-center text-muted py-4">No transactions recorded yet.</td></tr>';

    // Full table
    const fullBody = document.getElementById('adminTransactionsBody');
    fullBody.innerHTML = list.length
        ? list.map(tx => `
            <tr>
                <td class="account-chip small">${escapeHtml(tx.transactionReference)}</td>
                <td class="small">${formatDateTime(tx.createdAt)}</td>
                <td>${escapeHtml(tx.customerName)}</td>
                <td class="account-chip small">${escapeHtml(tx.accountNumber)}</td>
                <td><span class="badge bg-light text-dark border">${escapeHtml(tx.transactionType)}</span></td>
                <td class="account-chip small">${escapeHtml(tx.targetAccountNumber || '-')}</td>
                <td class="text-end fw-bold">${formatCurrency(tx.amount)}</td>
                <td class="text-end">${formatCurrency(tx.balanceAfter)}</td>
            </tr>
        `).join('')
        : '<tr><td colspan="8" class="text-center text-muted py-4">No transactions matching filter.</td></tr>';
}

async function loadAdminReport() {
    const res = await apiFetch('/api/admin/reports/summary');
    const r = res.data;
    const s = r.summary;

    document.getElementById('reportGeneratedAt').textContent = `Generated: ${formatDateTime(r.generatedAt)}`;
    document.getElementById('reportSummaryGrid').innerHTML = `
        <div class="col-md-4"><div class="p-3 bg-light rounded border"><div class="small text-muted">Total Customers</div><div class="fs-5 fw-bold">${s.totalCustomers} (${s.activeCustomers} active)</div></div></div>
        <div class="col-md-4"><div class="p-3 bg-light rounded border"><div class="small text-muted">Total Bank Accounts</div><div class="fs-5 fw-bold">${s.totalAccounts} (${s.activeAccounts} active)</div></div></div>
        <div class="col-md-4"><div class="p-3 bg-light rounded border"><div class="small text-muted">Total Bank Holdings</div><div class="fs-5 fw-bold text-primary">${formatCurrency(s.totalBankBalance)}</div></div></div>
        <div class="col-md-4"><div class="p-3 bg-light rounded border"><div class="small text-muted">Total Deposits (${r.depositCount})</div><div class="fs-5 fw-bold text-success">${formatCurrency(s.totalDeposits)}</div></div></div>
        <div class="col-md-4"><div class="p-3 bg-light rounded border"><div class="small text-muted">Total Withdrawals (${r.withdrawalCount})</div><div class="fs-5 fw-bold text-danger">${formatCurrency(s.totalWithdrawals)}</div></div></div>
        <div class="col-md-4"><div class="p-3 bg-light rounded border"><div class="small text-muted">Net Cash Flow</div><div class="fs-5 fw-bold">${formatCurrency(r.netCashFlow)}</div></div></div>
    `;
}

function bindAdminEvents() {
    document.getElementById('customerSearchBtn').addEventListener('click', () => {
        loadCustomers(document.getElementById('customerSearchInput').value).catch(err => showToast(err.message, 'error'));
    });

    document.getElementById('accountSearchBtn').addEventListener('click', () => {
        loadAdminAccounts(document.getElementById('accountSearchInput').value).catch(err => showToast(err.message, 'error'));
    });

    document.getElementById('adminTxTypeFilter').addEventListener('change', () => {
        loadAdminTransactions().catch(err => showToast(err.message, 'error'));
    });

    document.getElementById('editCustomerForm').addEventListener('submit', async (e) => {
        e.preventDefault();
        const id = document.getElementById('editCustId').value;
        const dob = document.getElementById('editCustDob').value;
        try {
            await apiFetch(`/api/admin/customers/${id}`, {
                method: 'PUT',
                body: JSON.stringify({
                    fullName: document.getElementById('editCustName').value.trim(),
                    phone: document.getElementById('editCustPhone').value.trim(),
                    address: document.getElementById('editCustAddress').value.trim(),
                    dateOfBirth: dob || null
                })
            });
            bootstrap.Modal.getInstance(document.getElementById('editCustomerModal')).hide();
            showToast('Customer details updated!');
            await refreshAllAdminData();
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    document.getElementById('adminCreateAccountForm').addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            await apiFetch('/api/admin/accounts', {
                method: 'POST',
                body: JSON.stringify({
                    userId: Number(document.getElementById('createAccCustomerId').value),
                    accountType: document.getElementById('createAccType').value,
                    initialDeposit: Number(document.getElementById('createAccDeposit').value || 0),
                    branchName: document.getElementById('createAccBranch').value.trim()
                })
            });
            bootstrap.Modal.getInstance(document.getElementById('adminCreateAccountModal')).hide();
            showToast('New bank account created!');
            await refreshAllAdminData();
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    document.getElementById('exportAdminReportBtn').addEventListener('click', async () => {
        try {
            await downloadProtectedFile('/api/admin/reports/export', 'banking-system-report.csv');
            showToast('Banking report exported');
        } catch (err) {
            showToast(err.message, 'error');
        }
    });
}
