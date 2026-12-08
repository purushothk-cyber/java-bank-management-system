const state = {
    accounts: [],
    selectedAccountNumber: null
};

const el = (id) => document.getElementById(id);

function formatCurrency(value) {
    const num = Number(value ?? 0);
    return new Intl.NumberFormat("en-US", {
        style: "currency",
        currency: "USD"
    }).format(Number.isNaN(num) ? 0 : num);
}

function formatDateTime(iso) {
    if (!iso) return "-";
    const d = new Date(iso);
    return Number.isNaN(d.getTime()) ? iso : d.toLocaleString();
}

function showToast(message, type = "success") {
    const container = el("toastContainer");
    const toast = document.createElement("div");
    toast.className = `toast toast-${type}`;
    toast.textContent = message;
    container.appendChild(toast);
    setTimeout(() => toast.remove(), 4200);
}

async function apiRequest(url, options = {}) {
    const response = await fetch(url, {
        headers: { "Content-Type": "application/json" },
        ...options
    });
    const text = await response.text();
    let data = null;
    if (text) {
        try {
            data = JSON.parse(text);
        } catch {
            data = { error: text };
        }
    }
    if (!response.ok) {
        throw new Error(data?.error || `Request failed (${response.status})`);
    }
    return data;
}

function openModal(id) {
    el(id).classList.remove("hidden");
}

function closeModal(id) {
    el(id).classList.add("hidden");
}

function updateStats(allAccounts) {
    const active = allAccounts.filter((a) => a.status === "ACTIVE");
    const closed = allAccounts.filter((a) => a.status === "CLOSED");
    const totalBalance = active.reduce((sum, a) => sum + Number(a.balance || 0), 0);
    const savingsCount = active.filter((a) => a.accountType === "SAVINGS").length;
    const currentCount = active.filter((a) => a.accountType === "CURRENT").length;

    el("statActiveCount").textContent = String(active.length);
    el("statTotalBalance").textContent = formatCurrency(totalBalance);
    el("statTypeSplit").textContent = `${savingsCount} / ${currentCount}`;
    el("statClosedCount").textContent = String(closed.length);

    const datalist = el("activeAccountSuggestions");
    datalist.innerHTML = "";
    for (const acc of active) {
        const opt = document.createElement("option");
        opt.value = acc.accountNumber;
        opt.label = `${acc.holderName} (${acc.accountTypeDisplay})`;
        datalist.appendChild(opt);
    }
}

async function loadAccounts() {
    const q = el("searchInput").value.trim();
    const type = el("typeFilter").value;
    const includeClosed = el("includeClosedToggle").checked;

    const params = new URLSearchParams();
    if (q) params.set("q", q);
    if (type !== "ALL") params.set("type", type);
    if (includeClosed) params.set("includeClosed", "true");

    try {
        const [filtered, allAccounts] = await Promise.all([
            apiRequest(`/api/accounts?${params.toString()}`),
            apiRequest("/api/accounts?includeClosed=true")
        ]);
        state.accounts = filtered;
        updateStats(allAccounts);
        renderAccountsTable(filtered);

        if (state.selectedAccountNumber) {
            await loadAccountDetails(state.selectedAccountNumber, true);
        }
    } catch (err) {
        showToast(err.message, "error");
    }
}

function createBadge(text, className) {
    const span = document.createElement("span");
    span.className = `pill ${className}`;
    span.textContent = text;
    return span;
}

function renderAccountsTable(accounts) {
    const tbody = el("accountsTableBody");
    tbody.innerHTML = "";

    if (!accounts.length) {
        const tr = document.createElement("tr");
        const td = document.createElement("td");
        td.colSpan = 7;
        td.className = "empty-cell";
        td.textContent = "No matching accounts found. Click '+ New Account' to create one.";
        tr.appendChild(td);
        tbody.appendChild(tr);
        return;
    }

    for (const acc of accounts) {
        const tr = document.createElement("tr");
        tr.className = "account-row" + (acc.accountNumber === state.selectedAccountNumber ? " selected" : "");
        tr.addEventListener("click", () => selectAccount(acc.accountNumber));

        const tdNum = document.createElement("td");
        tdNum.className = "mono strong";
        tdNum.textContent = acc.accountNumber;

        const tdHolder = document.createElement("td");
        tdHolder.textContent = acc.holderName;

        const tdType = document.createElement("td");
        tdType.appendChild(createBadge(
            acc.accountType === "SAVINGS" ? "Savings" : "Current",
            acc.accountType === "SAVINGS" ? "pill-savings" : "pill-current"
        ));

        const tdStatus = document.createElement("td");
        tdStatus.appendChild(createBadge(
            acc.statusDisplay,
            acc.status === "ACTIVE" ? "pill-active" : "pill-closed"
        ));

        const tdBal = document.createElement("td");
        tdBal.className = "num mono strong";
        tdBal.textContent = formatCurrency(acc.balance);

        const tdAvail = document.createElement("td");
        tdAvail.className = "num mono";
        tdAvail.textContent = formatCurrency(acc.availableFunds);

        const tdActions = document.createElement("td");
        tdActions.className = "actions-col";

        const isActive = acc.status === "ACTIVE";
        const depBtn = document.createElement("button");
        depBtn.className = "btn btn-success btn-sm";
        depBtn.type = "button";
        depBtn.textContent = "Deposit";
        depBtn.disabled = !isActive;
        depBtn.addEventListener("click", (e) => {
            e.stopPropagation();
            openCashModal("deposit", acc.accountNumber);
        });

        const wdBtn = document.createElement("button");
        wdBtn.className = "btn btn-warning btn-sm";
        wdBtn.type = "button";
        wdBtn.textContent = "Withdraw";
        wdBtn.disabled = !isActive;
        wdBtn.style.marginLeft = "4px";
        wdBtn.addEventListener("click", (e) => {
            e.stopPropagation();
            openCashModal("withdraw", acc.accountNumber);
        });

        tdActions.appendChild(depBtn);
        tdActions.appendChild(wdBtn);

        tr.append(tdNum, tdHolder, tdType, tdStatus, tdBal, tdAvail, tdActions);
        tbody.appendChild(tr);
    }
}

async function selectAccount(accountNumber) {
    state.selectedAccountNumber = accountNumber;
    renderAccountsTable(state.accounts);
    await loadAccountDetails(accountNumber, false);
}

async function loadAccountDetails(accountNumber, silentIfMissing) {
    try {
        const [acc, txs] = await Promise.all([
            apiRequest(`/api/accounts/${encodeURIComponent(accountNumber)}`),
            apiRequest(`/api/accounts/${encodeURIComponent(accountNumber)}/transactions`)
        ]);

        el("detailsEmptyState").classList.add("hidden");
        el("detailsContent").classList.remove("hidden");
        el("selectedAccountBadge").textContent = acc.accountNumber;
        el("selectedAccountBadge").className = "pill " + (acc.status === "ACTIVE" ? "pill-active" : "pill-closed");

        el("detailNumber").textContent = acc.accountNumber;
        el("detailHolder").textContent = acc.holderName;
        el("detailType").textContent = acc.accountTypeDisplay;
        el("detailStatus").textContent = acc.statusDisplay;
        el("detailBalance").textContent = formatCurrency(acc.balance);
        el("detailAvailable").textContent = formatCurrency(acc.availableFunds);
        el("detailPolicyLabel").textContent = acc.policyLabel;
        el("detailPolicyValue").textContent = formatCurrency(acc.policyLimit);
        el("detailCreatedAt").textContent = formatDateTime(acc.createdAt);

        if (acc.closedAt) {
            el("detailClosedRow").classList.remove("hidden");
            el("detailClosedAt").textContent = formatDateTime(acc.closedAt);
        } else {
            el("detailClosedRow").classList.add("hidden");
        }

        const isActive = acc.status === "ACTIVE";
        el("btnDetailDeposit").disabled = !isActive;
        el("btnDetailWithdraw").disabled = !isActive;
        el("btnDetailTransfer").disabled = !isActive;
        el("btnDetailClose").disabled = !isActive;

        renderTransactions(txs);
    } catch (err) {
        if (!silentIfMissing) {
            showToast(err.message, "error");
        }
    }
}

function renderTransactions(txs) {
    el("txCountBadge").textContent = String(txs.length);
    const tbody = el("transactionsTableBody");
    tbody.innerHTML = "";

    const ordered = [...txs].reverse();
    for (const tx of ordered) {
        const tr = document.createElement("tr");

        const tdType = document.createElement("td");
        const isCredit = tx.type === "DEPOSIT" || tx.type === "TRANSFER_IN" || tx.type === "ACCOUNT_OPENED";
        tdType.appendChild(createBadge(tx.typeDisplay, isCredit ? "pill-in" : "pill-out"));

        const tdAmt = document.createElement("td");
        tdAmt.className = "num mono";
        tdAmt.textContent = formatCurrency(tx.amount);

        const tdBal = document.createElement("td");
        tdBal.className = "num mono";
        tdBal.textContent = formatCurrency(tx.balanceAfter);

        const tdDesc = document.createElement("td");
        const mainText = document.createElement("span");
        mainText.textContent = tx.description || tx.transactionId;
        const meta = document.createElement("span");
        meta.className = "tx-desc";
        meta.textContent = `${tx.transactionId} • ${formatDateTime(tx.timestamp)}`;
        tdDesc.append(mainText, meta);

        tr.append(tdType, tdAmt, tdBal, tdDesc);
        tbody.appendChild(tr);
    }
}

function openCashModal(mode, accountNumber = "") {
    el("cashMode").value = mode;
    el("cashModalTitle").textContent = mode === "deposit" ? "Deposit Money" : "Withdraw Money";
    el("cashSubmitBtn").textContent = mode === "deposit" ? "Deposit" : "Withdraw";
    el("cashAccount").value = accountNumber || state.selectedAccountNumber || "";
    el("cashAmount").value = "";
    el("cashDescription").value = "";
    openModal("cashModal");
}

function updateCreatePolicyLabel() {
    const type = el("createType").value;
    el("createPolicyLabel").textContent = type === "SAVINGS"
        ? "Minimum Balance ($ — optional, default $500.00)"
        : "Overdraft Limit ($ — optional, default $1,000.00)";
}

document.querySelectorAll("[data-close]").forEach((btn) => {
    btn.addEventListener("click", () => closeModal(btn.getAttribute("data-close")));
});

el("createType").addEventListener("change", updateCreatePolicyLabel);
el("btnRefresh").addEventListener("click", loadAccounts);
el("searchInput").addEventListener("input", loadAccounts);
el("typeFilter").addEventListener("change", loadAccounts);
el("includeClosedToggle").addEventListener("change", loadAccounts);

el("btnOpenCreate").addEventListener("click", () => {
    el("createForm").reset();
    updateCreatePolicyLabel();
    openModal("createModal");
});

el("btnOpenTransfer").addEventListener("click", () => {
    el("transferForm").reset();
    if (state.selectedAccountNumber) {
        el("transferFrom").value = state.selectedAccountNumber;
    }
    openModal("transferModal");
});

el("btnDetailDeposit").addEventListener("click", () => openCashModal("deposit", state.selectedAccountNumber));
el("btnDetailWithdraw").addEventListener("click", () => openCashModal("withdraw", state.selectedAccountNumber));
el("btnDetailTransfer").addEventListener("click", () => {
    el("transferForm").reset();
    el("transferFrom").value = state.selectedAccountNumber || "";
    openModal("transferModal");
});

el("btnDetailClose").addEventListener("click", () => {
    const acc = state.accounts.find((a) => a.accountNumber === state.selectedAccountNumber);
    const balText = acc ? formatCurrency(acc.balance) : "";
    el("closeConfirmText").textContent =
        `Permanently close account ${state.selectedAccountNumber}? Remaining balance (${balText}) will be disbursed and no further transactions will be allowed.`;
    openModal("closeModal");
});

el("createForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    try {
        const created = await apiRequest("/api/accounts", {
            method: "POST",
            body: JSON.stringify({
                accountType: el("createType").value,
                holderName: el("createHolder").value,
                initialDeposit: el("createDeposit").value,
                policyLimit: el("createPolicy").value
            })
        });
        closeModal("createModal");
        showToast(`Created ${created.accountTypeDisplay} ${created.accountNumber}`);
        state.selectedAccountNumber = created.accountNumber;
        await loadAccounts();
    } catch (err) {
        showToast(err.message, "error");
    }
});

el("cashForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const mode = el("cashMode").value;
    const accNo = el("cashAccount").value.trim();
    try {
        const result = await apiRequest(`/api/accounts/${encodeURIComponent(accNo)}/${mode}`, {
            method: "POST",
            body: JSON.stringify({
                amount: el("cashAmount").value,
                description: el("cashDescription").value
            })
        });
        closeModal("cashModal");
        showToast(`${mode === "deposit" ? "Deposit" : "Withdrawal"} successful. New balance: ${formatCurrency(result.account.balance)}`);
        state.selectedAccountNumber = result.account.accountNumber;
        await loadAccounts();
    } catch (err) {
        showToast(err.message, "error");
    }
});

el("transferForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    try {
        const result = await apiRequest("/api/transfers", {
            method: "POST",
            body: JSON.stringify({
                fromAccountNumber: el("transferFrom").value,
                toAccountNumber: el("transferTo").value,
                amount: el("transferAmount").value,
                description: el("transferDescription").value
            })
        });
        closeModal("transferModal");
        showToast(`Transferred funds from ${result.fromAccount.accountNumber} to ${result.toAccount.accountNumber}`);
        state.selectedAccountNumber = result.fromAccount.accountNumber;
        await loadAccounts();
    } catch (err) {
        showToast(err.message, "error");
    }
});

el("btnConfirmClose").addEventListener("click", async () => {
    try {
        const result = await apiRequest(`/api/accounts/${encodeURIComponent(state.selectedAccountNumber)}/close`, {
            method: "POST"
        });
        closeModal("closeModal");
        showToast(`Account ${result.account.accountNumber} closed. Disbursed: ${formatCurrency(result.disbursedAmount)}`);
        await loadAccounts();
    } catch (err) {
        showToast(err.message, "error");
    }
});

loadAccounts();
