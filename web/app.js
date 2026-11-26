// Expense Splitter web UI — talks to the services through the Nginx gateway (same origin).
const $ = (sel) => document.querySelector(sel);

const state = {
  users: [],      // [{id, name, email}]
  groups: [],     // [{id, name, createdBy, memberIds}]
  groupId: null,  // selected group
};

// ---------- helpers ----------

async function api(method, path, body) {
  const res = await fetch(path, {
    method,
    headers: body ? { 'Content-Type': 'application/json' } : {},
    body: body ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  let data = null;
  try { data = text ? JSON.parse(text) : null; } catch { /* non-JSON (e.g. gateway error page) */ }
  if (!res.ok) throw new Error(data?.message || `Request failed (HTTP ${res.status})`);
  return data;
}

const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) =>
  ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const money = (n) => '₹' + Math.abs(Number(n)).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const userName = (id) => state.users.find((u) => u.id === id)?.name ?? `User ${id}`;
const currentGroup = () => state.groups.find((g) => g.id === state.groupId);

let toastTimer;
function toast(msg, isError = false) {
  const t = $('#toast');
  t.textContent = msg;
  t.className = 'show' + (isError ? ' error' : '');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => (t.className = ''), 3000);
}

/** Runs an async action, reporting failures as a toast. */
async function run(action, successMsg) {
  try {
    await action();
    if (successMsg) toast(successMsg);
  } catch (e) {
    toast(e.message, true);
  }
}

const options = (users, placeholder) =>
  (placeholder ? `<option value="">${esc(placeholder)}</option>` : '') +
  users.map((u) => `<option value="${u.id}">${esc(u.name)}</option>`).join('');

// ---------- loading ----------

async function loadUsers() {
  state.users = await api('GET', '/api/users');
  renderUsers();
}

async function loadGroups() {
  state.groups = await api('GET', '/api/groups');
  renderGroups();
}

async function refreshGroup() {
  const id = state.groupId;
  if (id == null) return;
  const [group, expenses, balances, transfers] = await Promise.all([
    api('GET', `/api/groups/${id}`),
    api('GET', `/api/expenses/groups/${id}`),
    api('GET', `/api/expenses/groups/${id}/balances`),
    api('GET', `/api/expenses/groups/${id}/simplify`),
  ]);
  state.groups = state.groups.map((g) => (g.id === id ? group : g));
  renderGroups();
  renderGroupView(group, expenses, balances, transfers);
}

// ---------- rendering ----------

function renderUsers() {
  $('#user-list').innerHTML = state.users.length
    ? state.users.map((u) => `<li><span>${esc(u.name)}</span><span class="muted small">${esc(u.email)}</span></li>`).join('')
    : '<li class="muted">No users yet</li>';
  document.querySelectorAll('.user-select').forEach((s) => (s.innerHTML = options(state.users, 'Created by…')));
}

function renderGroups() {
  $('#group-list').innerHTML = state.groups.length
    ? state.groups.map((g) => `
        <li data-group="${g.id}" class="${g.id === state.groupId ? 'active' : ''}">
          <span>${esc(g.name)}</span><span class="muted small">${g.memberIds.length} members</span>
        </li>`).join('')
    : '<li class="muted">No groups yet</li>';
}

function renderGroupView(group, expenses, balances, transfers) {
  $('#empty').hidden = true;
  $('#group-view').hidden = false;
  $('#group-title').textContent = group.name;
  $('#group-meta').textContent = `created by ${userName(group.createdBy)}`;

  const members = group.memberIds.map((id) => ({ id, name: userName(id) }));
  const nonMembers = state.users.filter((u) => !group.memberIds.includes(u.id));

  // Members
  $('#member-chips').innerHTML = members.map((m) => `
    <span class="chip">${esc(m.name)}
      <button type="button" title="Remove ${esc(m.name)}" data-remove="${m.id}">×</button>
    </span>`).join('');
  $('#member-select').innerHTML = nonMembers.length
    ? options(nonMembers, 'Add a user…')
    : '<option value="">Everyone is already a member</option>';
  $('#member-form button').disabled = !nonMembers.length;

  // Expense form
  $('#payer-select').innerHTML = options(members, 'Paid by…');
  $('#participant-boxes').innerHTML = members.map((m) => `
    <label><input type="checkbox" name="participants" value="${m.id}" checked> ${esc(m.name)}</label>`).join('');

  // Balances
  const max = Math.max(1, ...balances.map((b) => Math.abs(b.balance)));
  $('#balances').innerHTML = balances.length ? balances.map((b) => {
    const cls = b.balance > 0 ? 'pos' : b.balance < 0 ? 'neg' : '';
    const width = (Math.abs(b.balance) / max) * 50;
    const label = b.balance > 0 ? `gets ${money(b.balance)}` : b.balance < 0 ? `owes ${money(b.balance)}` : 'settled';
    return `
      <div class="balance">
        <span>${esc(b.name ?? userName(b.userId))}</span>
        <div class="bar-track">${cls ? `<div class="bar ${cls}" style="width:${width}%"></div>` : ''}</div>
        <span class="amt ${cls}-text">${label}</span>
      </div>`;
  }).join('') : '<p class="muted">No members</p>';

  // Simplified transfers
  $('#simplify').innerHTML = transfers.length ? transfers.map((t) => `
    <li>
      <span><strong>${esc(t.fromName)}</strong> pays <strong>${esc(t.toName)}</strong> ${money(t.amount)}</span>
      <button class="small" data-settle='${JSON.stringify({ fromUser: t.from, toUser: t.to, amount: t.amount })}'>Record</button>
    </li>`).join('') : '<li class="muted">All settled up 🎉</li>';

  // Expenses
  $('#expenses').innerHTML = expenses.length ? `
    <table>
      <thead><tr><th>Description</th><th>Paid by</th><th>Split</th><th class="num">Amount</th></tr></thead>
      <tbody>${expenses.slice().reverse().map((e) => `
        <tr>
          <td>${esc(e.description || '—')}<div class="muted small">${new Date(e.createdAt).toLocaleString()}</div></td>
          <td>${esc(userName(e.paidBy))}</td>
          <td class="muted">${e.splits.map((s) => `${esc(userName(s.userId))} ${money(s.share)}`).join(', ')}</td>
          <td class="num">${money(e.amount)}</td>
        </tr>`).join('')}
      </tbody>
    </table>` : '<p class="muted">No expenses yet</p>';
}

// ---------- events ----------

$('#user-form').addEventListener('submit', (ev) => {
  ev.preventDefault();
  const f = ev.target;
  run(async () => {
    await api('POST', '/api/users', { name: f.name.value.trim(), email: f.email.value.trim() });
    f.reset();
    await loadUsers();
    if (state.groupId != null) await refreshGroup();
  }, 'User added');
});

$('#group-form').addEventListener('submit', (ev) => {
  ev.preventDefault();
  const f = ev.target;
  run(async () => {
    const g = await api('POST', '/api/groups', { name: f.name.value.trim(), createdBy: Number(f.createdBy.value) });
    f.reset();
    state.groupId = g.id;
    await loadGroups();
    await refreshGroup();
  }, 'Group created');
});

$('#group-list').addEventListener('click', (ev) => {
  const li = ev.target.closest('[data-group]');
  if (!li) return;
  state.groupId = Number(li.dataset.group);
  run(refreshGroup);
});

$('#member-form').addEventListener('submit', (ev) => {
  ev.preventDefault();
  const userId = Number(ev.target.userId.value);
  if (!userId) return;
  run(async () => {
    await api('POST', `/api/groups/${state.groupId}/members`, { userId });
    await refreshGroup();
  }, `${userName(userId)} added`);
});

$('#member-chips').addEventListener('click', (ev) => {
  const btn = ev.target.closest('[data-remove]');
  if (!btn) return;
  const userId = Number(btn.dataset.remove);
  if (!confirm(`Remove ${userName(userId)} from ${currentGroup()?.name}?`)) return;
  run(async () => {
    await api('DELETE', `/api/groups/${state.groupId}/members/${userId}`);
    await refreshGroup();
  }, `${userName(userId)} removed`);
});

$('#expense-form').addEventListener('submit', (ev) => {
  ev.preventDefault();
  const f = ev.target;
  const participants = [...f.querySelectorAll('input[name=participants]:checked')].map((c) => Number(c.value));
  if (!participants.length) return toast('Pick at least one person to split with', true);
  run(async () => {
    await api('POST', '/api/expenses', {
      groupId: state.groupId,
      paidBy: Number(f.paidBy.value),
      amount: Number(f.amount.value),
      description: f.description.value.trim(),
      participants,
    });
    f.reset();
    await refreshGroup();
  }, 'Expense added');
});

$('#simplify').addEventListener('click', (ev) => {
  const btn = ev.target.closest('[data-settle]');
  if (!btn) return;
  const t = JSON.parse(btn.dataset.settle);
  if (!confirm(`Record that ${userName(t.fromUser)} paid ${userName(t.toUser)} ${money(t.amount)}?`)) return;
  run(async () => {
    await api('POST', '/api/settlements', { groupId: state.groupId, ...t });
    await refreshGroup();
  }, 'Payment recorded');
});

// ---------- start ----------

run(async () => {
  await loadUsers();
  await loadGroups();
});
