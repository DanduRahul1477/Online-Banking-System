/**
 * Customer Banking Dashboard logic.
 */
let customerAccounts = [];
let customerBeneficiaries = [];

document.addEventListener('DOMContentLoaded', () => {
    const user = AuthSession.requireRole('CUSTOMER');
    if (!user) return;

    document.getElementById('navUserName').textContent = user.fullName;
    bindNavigation();
    bindForms();
    refreshAllCustomerData();
});

function bindNavigation() {
    document.querySelectorAll('#customerSidebar .nav-link').forEach(link => {
        link.addEventListener('click', () => {
            switchSection(link.dataset.section);
            document.getElementById('customerSidebar').classList.remove('show');
        });
    });

    const toggle = document.getElementById('sidebarToggle');
    if (toggle) {
        toggle.addEventListener('click', () => {
            document.getElementById('customerSidebar').classList.toggle('show');
        });
    }
}

function switchSection(sectionId) {
    document.querySelectorAll('.dashboard-section').forEach(sec => sec.classList.add('d-none'));
    document.getElementById(sectionId).classList.remove('d-none');

    document.querySelectorAll('#customerSidebar .nav-link').forEach(link => {
        link.classList.toggle('active', link.dataset.section === sectionId);
    });
}

async function refreshAllCustomerData() {
    try {
        await Promise.all([
            loadAccounts(),
            loadProfile(),
            loadBeneficiaries(),
            loadTransactions()
        ]);
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function loadAccounts() {
    const res = await apiFetch('/api/customer/accounts');
    customerAccounts = res.data || [];

    const totalBalance = customerAccounts.reduce((sum, acc) => sum + Number(acc.balance || 0), 0);
    document.getElementById('totalBalanceValue').textContent = formatCurrency(totalBalance);
    document.getElementById('primaryAccountHint').textContent = customerAccounts.length
        ? `${customerAccounts.length} Bank Account(s) • Primary: ${customerAccounts[0].accountNumber}`
        : 'No bank accounts found';

    renderAccountCards();
    populateAccountDropdowns();
}

function renderAccountCards() {
    const container = document.getElementById('accountCardsContainer');
    if (!customerAccounts.length) {
        container.innerHTML = '<div class="col-12"><div class="bank-card p-4 text-center text-muted">No accounts available.</div></div>';
        return;
    }

    container.innerHTML = customerAccounts.map(acc => `
        <div class="col-md-6 col-xl-4">
            <div class="bank-card p-4 h-100">
                <div class="d-flex justify-content-between align-items-start mb-2">
                    <span class="badge bg-primary bg-opacity-10 text-primary fw-semibold">${escapeHtml(acc.accountType)}</span>
                    ${renderStatusBadge(acc.status)}
                </div>
                <div class="account-chip fw-bold fs-5 mb-1">${escapeHtml(acc.accountNumber)}</div>
                <div class="small text-muted mb-3">IFSC: ${escapeHtml(acc.ifscCode)} &bull; ${escapeHtml(acc.branchName)}</div>
                <div class="border-top pt-3 d-flex justify-content-between align-items-center">
                    <span class="small text-muted">Available Balance</span>
                    <span class="fs-5 fw-bold text-primary">${formatCurrency(acc.balance)}</span>
                </div>
            </div>
        </div>
    `).join('');
}

function populateAccountDropdowns() {
    const activeAccounts = customerAccounts.filter(a => a.status === 'ACTIVE');
    const activeOptions = activeAccounts.map(a =>
        `<option value="${escapeHtml(a.accountNumber)}">${escapeHtml(a.accountNumber)} (${escapeHtml(a.accountType)}) - ${formatCurrency(a.balance)}</option>`
    ).join('');

    const allOptions = customerAccounts.map(a =>
        `<option value="${escapeHtml(a.accountNumber)}">${escapeHtml(a.accountNumber)} (${escapeHtml(a.accountType)})</option>`
    ).join('');

    document.querySelectorAll('.account-select').forEach(sel => {
        sel.innerHTML = activeOptions || '<option value="">No active accounts</option>';
    });

    document.getElementById('balanceCheckSelect').innerHTML = allOptions || '<option value="">No accounts</option>';
    document.getElementById('historyAccountFilter').innerHTML = '<option value="">All My Accounts</option>' + allOptions;
}

async function loadProfile() {
    const res = await apiFetch('/api/customer/profile');
    const p = res.data;
    document.getElementById('navUserName').textContent = p.fullName;
    document.getElementById('profFullName').value = p.fullName || '';
    document.getElementById('profEmail').value = p.email || '';
    document.getElementById('profPhone').value = p.phone || '';
    document.getElementById('profDob').value = p.dateOfBirth || '';
    document.getElementById('profAddress').value = p.address || '';

    document.getElementById('profId').textContent = `#${p.id}`;
    document.getElementById('profStatus').innerHTML = renderStatusBadge(p.status);
    document.getElementById('profAccountCount').textContent = p.accountCount;
    document.getElementById('profCreatedAt').textContent = formatDateTime(p.createdAt);
}

async function loadBeneficiaries() {
    const res = await apiFetch('/api/customer/beneficiaries');
    customerBeneficiaries = res.data || [];

    const picker = document.getElementById('transferBeneficiaryPick');
    picker.innerHTML = '<option value="">-- Enter account number manually --</option>' +
        customerBeneficiaries.map(b =>
            `<option value="${escapeHtml(b.accountNumber)}">${escapeHtml(b.beneficiaryName)}${b.nickname ? ' (' + escapeHtml(b.nickname) + ')' : ''} - ${escapeHtml(b.accountNumber)}</option>`
        ).join('');

    const tbody = document.getElementById('beneficiariesTableBody');
    if (!customerBeneficiaries.length) {
        tbody.innerHTML = '<tr><td colspan="4" class="text-center text-muted py-4">No saved beneficiaries yet.</td></tr>';
        return;
    }

    tbody.innerHTML = customerBeneficiaries.map(b => `
        <tr>
            <td>
                <div class="fw-semibold">${escapeHtml(b.beneficiaryName)}</div>
                ${b.nickname ? `<small class="text-muted">${escapeHtml(b.nickname)}</small>` : ''}
            </td>
            <td class="account-chip">${escapeHtml(b.accountNumber)}</td>
            <td>
                <div>${escapeHtml(b.bankName)}</div>
                <small class="text-muted">${escapeHtml(b.ifscCode)}</small>
            </td>
            <td class="text-end">
                <button class="btn btn-outline-primary btn-sm me-1" onclick="useBeneficiary('${escapeHtml(b.accountNumber)}')">Transfer</button>
                <button class="btn btn-outline-danger btn-sm" onclick="removeBeneficiary(${b.id})"><i class="bi bi-trash"></i></button>
            </td>
        </tr>
    `).join('');
}

function useBeneficiary(accNum) {
    switchSection('transferSection');
    document.getElementById('transferToAccount').value = accNum;
}

async function removeBeneficiary(id) {
    try {
        await apiFetch(`/api/customer/beneficiaries/${id}`, { method: 'DELETE' });
        showToast('Beneficiary removed');
        await loadBeneficiaries();
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function loadTransactions() {
    const acc = document.getElementById('historyAccountFilter').value;
    const type = document.getElementById('historyTypeFilter').value;
    const params = new URLSearchParams();
    if (acc) params.append('accountNumber', acc);
    if (type) params.append('type', type);

    const url = '/api/customer/transactions' + (params.toString() ? `?${params.toString()}` : '');
    const res = await apiFetch(url);
    const list = res.data || [];

    renderTransactionTable('recentTransactionsBody', list.slice(0, 5), true);
    renderTransactionTable('fullHistoryBody', list, false);
}

function renderTransactionTable(tbodyId, transactions, isCompact) {
    const tbody = document.getElementById(tbodyId);
    const colSpan = isCompact ? 6 : 8;
    if (!transactions.length) {
        tbody.innerHTML = `<tr><td colspan="${colSpan}" class="text-center text-muted py-4">No transactions recorded yet.</td></tr>`;
        return;
    }

    tbody.innerHTML = transactions.map(tx => {
        const isCredit = tx.transactionType === 'DEPOSIT' || tx.transactionType === 'TRANSFER_IN';
        const amountClass = isCredit ? 'text-success fw-bold' : 'text-danger fw-bold';
        const sign = isCredit ? '+' : '-';

        if (isCompact) {
            return `
                <tr>
                    <td class="small">${formatDateTime(tx.createdAt)}</td>
                    <td class="account-chip small">${escapeHtml(tx.accountNumber)}</td>
                    <td><span class="badge bg-light text-dark border">${escapeHtml(tx.transactionType)}</span></td>
                    <td class="small">${escapeHtml(tx.description || '-')}</td>
                    <td class="text-end ${amountClass}">${sign}${formatCurrency(tx.amount)}</td>
                    <td class="text-end fw-semibold">${formatCurrency(tx.balanceAfter)}</td>
                </tr>
            `;
        }

        return `
            <tr>
                <td class="small account-chip">${escapeHtml(tx.transactionReference)}</td>
                <td class="small">${formatDateTime(tx.createdAt)}</td>
                <td class="account-chip small">${escapeHtml(tx.accountNumber)}</td>
                <td><span class="badge bg-light text-dark border">${escapeHtml(tx.transactionType)}</span></td>
                <td class="account-chip small">${escapeHtml(tx.targetAccountNumber || '-')}</td>
                <td class="small">${escapeHtml(tx.description || '-')}</td>
                <td class="text-end ${amountClass}">${sign}${formatCurrency(tx.amount)}</td>
                <td class="text-end fw-semibold">${formatCurrency(tx.balanceAfter)}</td>
            </tr>
        `;
    }).join('');
}

function bindForms() {
    document.getElementById('checkBalanceBtn').addEventListener('click', async () => {
        const accNum = document.getElementById('balanceCheckSelect').value;
        if (!accNum) return;
        try {
            const res = await apiFetch(`/api/customer/accounts/${encodeURIComponent(accNum)}/balance`);
            const a = res.data;
            document.getElementById('balanceEnquiryResult').innerHTML = `
                <div class="d-flex justify-content-between align-items-center">
                    <div>
                        <div class="fw-bold text-dark">Account ${escapeHtml(a.accountNumber)} (${escapeHtml(a.accountType)})</div>
                        <div class="text-muted">Status: ${escapeHtml(a.status)} &bull; IFSC: ${escapeHtml(a.ifscCode)}</div>
                    </div>
                    <div class="fs-5 fw-bold text-primary">${formatCurrency(a.balance)}</div>
                </div>
            `;
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    document.getElementById('depositForm').addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            await apiFetch('/api/customer/transactions/deposit', {
                method: 'POST',
                body: JSON.stringify({
                    accountNumber: document.getElementById('depositAccount').value,
                    amount: Number(document.getElementById('depositAmount').value),
                    description: document.getElementById('depositDesc').value
                })
            });
            e.target.reset();
            showToast('Deposit completed successfully!');
            await refreshAllCustomerData();
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    document.getElementById('withdrawForm').addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            await apiFetch('/api/customer/transactions/withdraw', {
                method: 'POST',
                body: JSON.stringify({
                    accountNumber: document.getElementById('withdrawAccount').value,
                    amount: Number(document.getElementById('withdrawAmount').value),
                    description: document.getElementById('withdrawDesc').value
                })
            });
            e.target.reset();
            showToast('Withdrawal completed successfully!');
            await refreshAllCustomerData();
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    document.getElementById('transferBeneficiaryPick').addEventListener('change', (e) => {
        if (e.target.value) {
            document.getElementById('transferToAccount').value = e.target.value;
        }
    });

    document.getElementById('transferForm').addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            await apiFetch('/api/customer/transactions/transfer', {
                method: 'POST',
                body: JSON.stringify({
                    fromAccountNumber: document.getElementById('transferFromAccount').value,
                    toAccountNumber: document.getElementById('transferToAccount').value.trim(),
                    amount: Number(document.getElementById('transferAmount').value),
                    description: document.getElementById('transferDesc').value
                })
            });
            e.target.reset();
            showToast('Fund transfer completed successfully!');
            await refreshAllCustomerData();
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    document.getElementById('beneficiaryForm').addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            await apiFetch('/api/customer/beneficiaries', {
                method: 'POST',
                body: JSON.stringify({
                    beneficiaryName: document.getElementById('benName').value.trim(),
                    accountNumber: document.getElementById('benAccount').value.trim(),
                    bankName: document.getElementById('benBank').value.trim(),
                    ifscCode: document.getElementById('benIfsc').value.trim(),
                    nickname: document.getElementById('benNickname').value.trim()
                })
            });
            e.target.reset();
            document.getElementById('benBank').value = 'Horizon Online Bank';
            document.getElementById('benIfsc').value = 'OBS0001001';
            showToast('Beneficiary saved!');
            await loadBeneficiaries();
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    document.getElementById('applyHistoryFilterBtn').addEventListener('click', () => {
        loadTransactions().catch(err => showToast(err.message, 'error'));
    });

    document.getElementById('downloadStatementBtn').addEventListener('click', async () => {
        try {
            const acc = document.getElementById('historyAccountFilter').value;
            const url = '/api/customer/transactions/statement' + (acc ? `?accountNumber=${encodeURIComponent(acc)}` : '');
            const fname = acc ? `statement-${acc}.csv` : 'account-statement.csv';
            await downloadProtectedFile(url, fname);
            showToast('Statement downloaded');
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    document.getElementById('profileForm').addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            const dob = document.getElementById('profDob').value;
            await apiFetch('/api/customer/profile', {
                method: 'PUT',
                body: JSON.stringify({
                    fullName: document.getElementById('profFullName').value.trim(),
                    phone: document.getElementById('profPhone').value.trim(),
                    address: document.getElementById('profAddress').value.trim(),
                    dateOfBirth: dob || null
                })
            });
            showToast('Personal details updated successfully!');
            await loadProfile();
        } catch (err) {
            showToast(err.message, 'error');
        }
    });

    document.getElementById('newAccountForm').addEventListener('submit', async (e) => {
        e.preventDefault();
        try {
            await apiFetch('/api/customer/accounts', {
                method: 'POST',
                body: JSON.stringify({
                    accountType: document.getElementById('newAccountType').value,
                    initialDeposit: Number(document.getElementById('newAccountDeposit').value || 0),
                    branchName: document.getElementById('newAccountBranch').value.trim()
                })
            });
            bootstrap.Modal.getInstance(document.getElementById('newAccountModal')).hide();
            showToast('New bank account opened!');
            await refreshAllCustomerData();
        } catch (err) {
            showToast(err.message, 'error');
        }
    });
}
