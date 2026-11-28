const API = '/api';

const LABELS = {
  ADMIN: 'Admin',
  PROJECT_MANAGER: 'Project Manager',
  TEAM_MEMBER: 'Team Member',
  PLANNED: 'Planned',
  IN_PROGRESS: 'In Progress',
  COMPLETED: 'Completed',
  TODO: 'To Do',
  HIGH: 'High',
  MEDIUM: 'Medium',
  LOW: 'Low',
  PROJECT_CREATED: 'Project Created',
  PROJECT_UPDATED: 'Project Updated',
  PROJECT_DELETED: 'Project Deleted',
  TASK_ASSIGNED: 'Task Assigned',
  TASK_UPDATED: 'Task Updated',
  TASK_DELETED: 'Task Deleted',
  USER_REGISTERED: 'New Sign-Up',
  USER_CREATED: 'User Added',
  USER_UPDATED: 'User Updated',
  USER_DELETED: 'User Removed',
  PROFILE_UPDATED: 'Profile Updated',
  SETTINGS_UPDATED: 'Settings Saved'
};

function friendly(code = '') {
  return LABELS[code] || String(code).replace(/_/g, ' ');
}

let state = {
  me: null,
  settings: {},
  dashboard: {},
  projects: [],
  tasks: [],
  users: [],
  reports: { projects: [], members: [] },
  activities: [],
  activeTab: 'overviewSection'
};

async function api(path, options = {}) {
  const res = await fetch(API + path, {
    credentials: 'same-origin',
    headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
    ...options
  });
  let data = {};
  try {
    data = await res.json();
  } catch {}
  if (!res.ok) {
    throw new Error(data.message || `Request failed (${res.status})`);
  }
  return data;
}

function escapeHtml(s = '') {
  return String(s).replace(/[&<>"']/g, c => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  }[c]));
}

function showToast(message, isError = false) {
  const el = document.getElementById('toastBanner');
  if (!el) return;
  el.textContent = message;
  el.classList.toggle('error', isError);
  el.classList.remove('hidden');
  clearTimeout(window.__toastTimer);
  window.__toastTimer = setTimeout(() => el.classList.add('hidden'), 4500);
}

// --- Auth Page ---

function showAuth(which, preserveMsg = false) {
  document.getElementById('loginForm').classList.toggle('hidden', which !== 'login');
  document.getElementById('registerForm').classList.toggle('hidden', which !== 'register');
  document.getElementById('loginTab').classList.toggle('active', which === 'login');
  document.getElementById('registerTab').classList.toggle('active', which === 'register');
  if (!preserveMsg) {
    document.getElementById('loginMessage').textContent = '';
    document.getElementById('registerMessage').textContent = '';
  }
}

function fillDemo(email, password) {
  showAuth('login');
  document.getElementById('loginEmail').value = email;
  document.getElementById('loginPassword').value = password;
}

async function login(e) {
  e.preventDefault();
  const msg = document.getElementById('loginMessage');
  msg.style.color = '#c6535d';
  msg.textContent = '';
  try {
    await api('/login', {
      method: 'POST',
      body: JSON.stringify({
        email: document.getElementById('loginEmail').value,
        password: document.getElementById('loginPassword').value
      })
    });
    location.href = '/dashboard.html';
  } catch (err) {
    msg.textContent = err.message;
  }
}

async function register(e) {
  e.preventDefault();
  const msg = document.getElementById('registerMessage');
  msg.textContent = '';
  try {
    const emailVal = document.getElementById('registerEmail').value;
    await api('/register', {
      method: 'POST',
      body: JSON.stringify({
        name: document.getElementById('registerName').value,
        email: emailVal,
        password: document.getElementById('registerPassword').value
      })
    });
    document.getElementById('loginEmail').value = emailVal;
    document.getElementById('loginPassword').value = '';
    showAuth('login', true);
    const loginMsg = document.getElementById('loginMessage');
    loginMsg.style.color = '#24966b';
    loginMsg.textContent = 'Account created! Enter your password and click Sign in.';
    e.target.reset();
  } catch (err) {
    msg.style.color = '#c6535d';
    msg.textContent = err.message;
  }
}

async function logout() {
  try { await api('/logout', { method: 'POST' }); } catch {}
  location.href = '/';
}

async function initAuthPage() {
  try {
    const s = await api('/settings');
    if (s.siteName) {
      document.title = `${s.siteName} · Sign in`;
      const titleEl = document.getElementById('authAppTitle');
      if (titleEl && s.siteName !== 'ProjectPilot') titleEl.textContent = s.siteName;
    }
    if (s.teamName) {
      const badge = document.getElementById('teamBadge');
      if (badge) badge.textContent = s.teamName;
    }
    if (s.maintenanceNotice) {
      const notice = document.getElementById('authNotice');
      if (notice) {
        notice.textContent = s.maintenanceNotice;
        notice.classList.remove('hidden');
      }
    }
    if (s.allowRegistration === 'false') {
      const regBtn = document.getElementById('registerTab');
      if (regBtn) regBtn.classList.add('hidden');
    }
  } catch {}
}

// --- Dashboard Navigation & Initialization ---

function getRoleTabs(role) {
  if (role === 'ADMIN') {
    return [
      { id: 'overviewSection', label: 'Overview' },
      { id: 'usersSection', label: 'User Management' },
      { id: 'projectsSection', label: 'Project Management' },
      { id: 'tasksSection', label: 'All Tasks' },
      { id: 'metricsSection', label: 'Performance Metrics' },
      { id: 'settingsSection', label: 'System Settings' }
    ];
  }
  if (role === 'PROJECT_MANAGER') {
    return [
      { id: 'overviewSection', label: 'Overview' },
      { id: 'projectsSection', label: 'Project Overview' },
      { id: 'tasksSection', label: 'Task Management' },
      { id: 'reportsSection', label: 'Progress Reports' },
      { id: 'teamSection', label: 'Team Overview' },
      { id: 'profileSection', label: 'My Profile' }
    ];
  }
  return [
    { id: 'overviewSection', label: 'Overview' },
    { id: 'tasksSection', label: 'My Task List' },
    { id: 'projectsSection', label: 'Project Details' },
    { id: 'activitySection', label: 'Activity Feed' },
    { id: 'profileSection', label: 'Profile Management' }
  ];
}

function switchTab(sectionId) {
  state.activeTab = sectionId;
  document.querySelectorAll('.tab-view').forEach(sec => {
    sec.classList.toggle('hidden', sec.id !== sectionId);
  });
  document.querySelectorAll('#sideNav .nav-item').forEach(btn => {
    btn.classList.toggle('active', btn.dataset.target === sectionId);
  });
}

async function loadAll() {
  try {
    const [me, settings, dashboard, projects, tasks, activities] = await Promise.all([
      api('/me'),
      api('/settings'),
      api('/dashboard'),
      api('/projects'),
      api('/tasks'),
      api('/activity')
    ]);

    state.me = me;
    state.settings = settings;
    state.dashboard = dashboard;
    state.projects = projects;
    state.tasks = tasks;
    state.activities = activities;

    if (me.role === 'ADMIN' || me.role === 'PROJECT_MANAGER') {
      const [users, reports] = await Promise.all([
        api('/users'),
        api('/reports/progress')
      ]);
      state.users = users;
      state.reports = reports;
    } else {
      state.users = [];
      state.reports = { projects: [], members: [] };
    }

    applyBrandingAndRoleChrome();
    renderStats();
    renderRoleSections();
    switchTab(state.activeTab);
  } catch (err) {
    location.href = '/';
  }
}

function applyBrandingAndRoleChrome() {
  const { me, settings } = state;
  const isAdmin = me.role === 'ADMIN';
  const isManager = me.role === 'PROJECT_MANAGER';
  const canManageWork = isAdmin || isManager;

  const siteName = settings.siteName || 'ProjectPilot';
  const teamName = settings.teamName || 'The Semicolons';
  const roleLabel = friendly(me.role);

  document.title = `${siteName} · ${roleLabel}`;
  document.getElementById('brandTitle').textContent = siteName;
  document.getElementById('brandTeam').textContent = teamName;

  document.getElementById('sideName').textContent = me.name;
  document.getElementById('sideRole').textContent = roleLabel;
  document.getElementById('avatar').textContent = me.name.charAt(0).toUpperCase();
  document.getElementById('roleBadge').textContent = roleLabel;

  const banner = document.getElementById('maintenanceBanner');
  if (settings.maintenanceNotice) {
    banner.textContent = settings.maintenanceNotice;
    banner.classList.remove('hidden');
  } else {
    banner.classList.add('hidden');
  }

  document.getElementById('greeting').textContent = `Hi, ${me.name.split(' ')[0]}`;
  document.getElementById('welcomeTag').textContent = `${teamName.toUpperCase()} · ${siteName.toUpperCase()}`;

  if (isAdmin) {
    document.getElementById('dashboardEyebrow').textContent = 'ADMIN DASHBOARD';
    document.getElementById('welcomeTitle').textContent = 'Manage users, projects & system settings.';
    document.getElementById('welcomeSubtitle').textContent = 'Everything is organized in the left menu—click any tab to get started.';
    document.getElementById('projectsHeading').textContent = 'Project Management';
    document.getElementById('projectsSub').textContent = 'Create, edit, or delete any project in the workspace.';
    document.getElementById('tasksHeading').textContent = 'All Tasks';
    document.getElementById('tasksSub').textContent = 'Assign, edit, or update tasks across all projects.';
    document.getElementById('quickLinks').innerHTML = `
      <button class="quick-btn" onclick="switchTab('usersSection')">Manage Users</button>
      <button class="quick-btn" onclick="switchTab('projectsSection')">Manage Projects</button>
      <button class="quick-btn" onclick="switchTab('metricsSection')">Performance Metrics</button>
      <button class="quick-btn" onclick="switchTab('settingsSection')">System Settings</button>
    `;
  } else if (isManager) {
    document.getElementById('dashboardEyebrow').textContent = 'PROJECT MANAGER DASHBOARD';
    document.getElementById('welcomeTitle').textContent = 'Plan projects, assign tasks & track progress.';
    document.getElementById('welcomeSubtitle').textContent = 'Use the menu on the left to switch between projects, tasks, reports, and your team.';
    document.getElementById('projectsHeading').textContent = 'Project Overview';
    document.getElementById('projectsSub').textContent = 'Create projects, set deadlines, and monitor completion progress.';
    document.getElementById('tasksHeading').textContent = 'Task Management';
    document.getElementById('tasksSub').textContent = 'Assign tasks to team members and track their status.';
    document.getElementById('quickLinks').innerHTML = `
      <button class="quick-btn" onclick="openProjectModal()">＋ Create Project</button>
      <button class="quick-btn" onclick="openTaskModal()">＋ Assign Task</button>
      <button class="quick-btn" onclick="switchTab('reportsSection')">View Progress Reports</button>
      <button class="quick-btn" onclick="switchTab('teamSection')">Team Overview</button>
    `;
  } else {
    document.getElementById('dashboardEyebrow').textContent = 'TEAM MEMBER DASHBOARD';
    document.getElementById('welcomeTitle').textContent = 'Track your tasks & project deadlines.';
    document.getElementById('welcomeSubtitle').textContent = 'Pick a tab from the left menu to update your tasks, view projects, or edit your profile.';
    document.getElementById('projectsHeading').textContent = 'Project Details';
    document.getElementById('projectsSub').textContent = 'Projects and deadlines linked to your assigned tasks.';
    document.getElementById('tasksHeading').textContent = 'My Task List';
    document.getElementById('tasksSub').textContent = 'Change the Status dropdown on any task to report your progress.';
    document.getElementById('quickLinks').innerHTML = `
      <button class="quick-btn" onclick="switchTab('tasksSection')">Go to My Tasks</button>
      <button class="quick-btn" onclick="switchTab('projectsSection')">View Project Details</button>
      <button class="quick-btn" onclick="switchTab('profileSection')">Edit My Profile</button>
    `;
  }

  document.getElementById('newUserBtn').classList.toggle('hidden', !isAdmin);
  document.getElementById('newProjectBtn').classList.toggle('hidden', !canManageWork);
  document.getElementById('newTaskBtn').classList.toggle('hidden', !canManageWork);
  document.getElementById('sectionNewProjectBtn').classList.toggle('hidden', !canManageWork);
  document.getElementById('sectionNewTaskBtn').classList.toggle('hidden', !canManageWork);
  document.getElementById('taskActionsHeader').classList.toggle('hidden', !canManageWork);

  const tabs = getRoleTabs(me.role);
  if (!tabs.some(t => t.id === state.activeTab)) {
    state.activeTab = tabs[0].id;
  }

  document.getElementById('sideNav').innerHTML = tabs
    .map(t => `<button type="button" class="nav-item" data-target="${t.id}" onclick="switchTab('${t.id}')">${escapeHtml(t.label)}</button>`)
    .join('');
}

function renderStats() {
  const { me, dashboard: d } = state;
  const cards = me.role === 'ADMIN'
    ? [
        { cls: 'violet', icon: '👤', label: 'Total Users', value: d.totalUsers ?? 0, sub: 'Active accounts' },
        { cls: 'blue', icon: '📁', label: 'Total Projects', value: d.totalProjects ?? 0, sub: 'In workspace' },
        { cls: 'amber', icon: '📋', label: 'Total Tasks', value: d.totalTasks ?? 0, sub: `${d.inProgressTasks ?? 0} in progress` },
        { cls: 'green', icon: '✓', label: 'Completion Rate', value: `${d.completionRate ?? 0}%`, sub: `${d.completedTasks ?? 0} finished` }
      ]
    : [
        { cls: 'violet', icon: '📁', label: me.role === 'TEAM_MEMBER' ? 'My Projects' : 'Total Projects', value: d.totalProjects ?? 0, sub: 'Active & planned' },
        { cls: 'blue', icon: '📋', label: me.role === 'TEAM_MEMBER' ? 'Assigned Tasks' : 'Total Tasks', value: d.totalTasks ?? 0, sub: `${d.pendingTasks ?? 0} to do` },
        { cls: 'amber', icon: '◷', label: 'In Progress', value: d.inProgressTasks ?? 0, sub: 'Currently active' },
        { cls: 'green', icon: '✓', label: 'Completed', value: d.completedTasks ?? 0, sub: `${d.completionRate ?? 0}% done` }
      ];

  document.getElementById('statsGrid').innerHTML = cards.map(c => `
    <article class="stat-card">
      <span class="stat-icon ${c.cls}">${c.icon}</span>
      <p>${c.label}</p>
      <strong>${c.value}</strong>
      <small>${c.sub}</small>
    </article>
  `).join('');
}

function renderRoleSections() {
  const { me } = state;
  renderProjects();
  renderTasks();
  renderActivityFeed();
  fillProfileForm();

  if (me.role === 'ADMIN' || me.role === 'PROJECT_MANAGER') {
    renderProgressReports();
    renderTeamOverview();
  }
  if (me.role === 'ADMIN') {
    renderPerformanceMetrics();
    renderUsersTable();
    fillSettingsForm();
  }
}

// --- Admin: Performance Metrics ---

function renderBarRow(label, count, total, fillClass = '') {
  const pct = total > 0 ? Math.round((count * 100) / total) : 0;
  return `
    <div class="bar-row">
      <div class="bar-label"><span>${escapeHtml(label)}</span><small>${count} (${pct}%)</small></div>
      <div class="progress-track"><div class="progress-fill ${fillClass}" style="width:${pct}%"></div></div>
    </div>
  `;
}

function renderPerformanceMetrics() {
  const d = state.dashboard;
  const usersByRole = d.usersByRole || {};
  const projectsByStatus = d.projectsByStatus || {};
  const tasksByPriority = d.tasksByPriority || {};
  const totalUsers = d.totalUsers || 0;
  const totalProjects = d.totalProjects || 0;
  const totalTasks = d.totalTasks || 0;

  document.getElementById('metricsCharts').innerHTML = `
    <article class="chart-card">
      <h3>Users by Role (${totalUsers} total)</h3>
      ${renderBarRow('Admins', usersByRole.ADMIN || 0, totalUsers, '')}
      ${renderBarRow('Project Managers', usersByRole.PROJECT_MANAGER || 0, totalUsers, 'blue')}
      ${renderBarRow('Team Members', usersByRole.TEAM_MEMBER || 0, totalUsers, 'green')}
    </article>
    <article class="chart-card">
      <h3>Projects by Status (${totalProjects} total)</h3>
      ${renderBarRow('Planned', projectsByStatus.PLANNED || 0, totalProjects, 'amber')}
      ${renderBarRow('In Progress', projectsByStatus.IN_PROGRESS || 0, totalProjects, 'blue')}
      ${renderBarRow('Completed', projectsByStatus.COMPLETED || 0, totalProjects, 'green')}
    </article>
    <article class="chart-card">
      <h3>Tasks by Priority (${totalTasks} total)</h3>
      ${renderBarRow('High Priority', tasksByPriority.HIGH || 0, totalTasks, 'amber')}
      ${renderBarRow('Medium Priority', tasksByPriority.MEDIUM || 0, totalTasks, 'blue')}
      ${renderBarRow('Low Priority', tasksByPriority.LOW || 0, totalTasks, 'green')}
    </article>
    <article class="chart-card">
      <h3>Task Completion Overview</h3>
      ${renderBarRow('Completed', d.completedTasks || 0, totalTasks, 'green')}
      ${renderBarRow('In Progress', d.inProgressTasks || 0, totalTasks, 'blue')}
      ${renderBarRow('To Do', d.pendingTasks || 0, totalTasks, 'amber')}
      <p class="hint">Total activity events logged: <strong>${d.totalActivities ?? 0}</strong></p>
    </article>
  `;
}

// --- Admin: User Management ---

function rolePillClass(role) {
  if (role === 'ADMIN') return 'pill red';
  if (role === 'PROJECT_MANAGER') return 'pill blue';
  return 'pill green';
}

function renderUsersTable() {
  const tbody = document.getElementById('userTableBody');
  tbody.innerHTML = state.users.length
    ? state.users.map(u => `
      <tr>
        <td class="cell-title">${escapeHtml(u.name)}</td>
        <td>${escapeHtml(u.email)}</td>
        <td><span class="${rolePillClass(u.role)}">${escapeHtml(friendly(u.role))}</span></td>
        <td class="right">
          <div class="action-group">
            <button class="small-btn" onclick="openUserModal(${u.id})">Edit</button>
            ${u.id !== state.me.id ? `<button class="small-btn danger" onclick="deleteUser(${u.id})">Delete</button>` : ''}
          </div>
        </td>
      </tr>
    `).join('')
    : '<tr><td colspan="4" class="empty">No users found.</td></tr>';
}

function openUserModal(userId = null) {
  document.getElementById('userMessage').textContent = '';
  const editIdEl = document.getElementById('editUserId');
  const titleEl = document.getElementById('userModalTitle');
  const submitEl = document.getElementById('userSubmitBtn');
  const passEl = document.getElementById('userPassword');
  const passHint = document.getElementById('userPasswordHint');

  if (userId) {
    const u = state.users.find(x => x.id === userId);
    if (!u) return;
    editIdEl.value = u.id;
    titleEl.textContent = 'Edit user';
    submitEl.textContent = 'Save Changes';
    document.getElementById('userName').value = u.name;
    document.getElementById('userEmail').value = u.email;
    document.getElementById('userRole').value = u.role;
    passEl.value = '';
    passEl.required = false;
    passHint.textContent = '(leave blank to keep current password)';
  } else {
    editIdEl.value = '';
    titleEl.textContent = 'Add new user';
    submitEl.textContent = 'Create User';
    document.getElementById('userName').value = '';
    document.getElementById('userEmail').value = '';
    document.getElementById('userRole').value = 'TEAM_MEMBER';
    passEl.value = '';
    passEl.required = true;
    passHint.textContent = '(at least 6 characters)';
  }
  document.getElementById('userModal').classList.remove('hidden');
}

function closeUserModal() {
  document.getElementById('userModal').classList.add('hidden');
}

async function saveUser(e) {
  e.preventDefault();
  const msg = document.getElementById('userMessage');
  msg.textContent = '';
  const id = document.getElementById('editUserId').value;
  const payload = {
    name: document.getElementById('userName').value,
    email: document.getElementById('userEmail').value,
    role: document.getElementById('userRole').value,
    password: document.getElementById('userPassword').value
  };
  try {
    const res = id
      ? await api('/users/' + id, { method: 'PUT', body: JSON.stringify(payload) })
      : await api('/users', { method: 'POST', body: JSON.stringify(payload) });
    closeUserModal();
    showToast(res.message || 'User saved successfully.');
    await loadAll();
  } catch (err) {
    msg.textContent = err.message;
  }
}

async function deleteUser(id) {
  if (!confirm('Are you sure you want to delete this user?')) return;
  try {
    const res = await api('/users/' + id, { method: 'DELETE' });
    showToast(res.message || 'User deleted successfully.');
    await loadAll();
  } catch (err) {
    showToast(err.message, true);
  }
}

// --- Projects ---

function statusPillClass(status) {
  if (status === 'COMPLETED') return 'pill green';
  if (status === 'IN_PROGRESS') return 'pill blue';
  return 'pill amber';
}

function renderProjects() {
  const el = document.getElementById('projectList');
  const canManage = ['ADMIN', 'PROJECT_MANAGER'].includes(state.me.role);
  const reportById = new Map((state.reports.projects || []).map(r => [r.id, r]));

  el.innerHTML = state.projects.length
    ? state.projects.map(p => {
        const rep = reportById.get(p.id);
        const pct = rep ? rep.progressPercent : (p.status === 'COMPLETED' ? 100 : 0);
        const taskSummary = rep ? `${rep.completedTasks} of ${rep.totalTasks} tasks done` : '';
        return `
          <article class="project-card">
            <div class="project-head">
              <span class="${statusPillClass(p.status)}">${escapeHtml(friendly(p.status || 'PLANNED'))}</span>
              <span class="cell-sub">Project #${p.id}</span>
            </div>
            <h3>${escapeHtml(p.name)}</h3>
            <p>${escapeHtml(p.description || 'No description added yet.')}</p>
            ${rep ? `
              <div class="bar-row">
                <div class="bar-label"><span>Completion</span><small>${pct}% (${taskSummary})</small></div>
                <div class="progress-track"><div class="progress-fill green" style="width:${pct}%"></div></div>
              </div>
            ` : ''}
            <div class="meta">
              <span>Start: ${escapeHtml(p.startDate || 'Not set')}</span>
              <span>Due: ${escapeHtml(p.endDate || 'Not set')}</span>
              <span>Lead: ${escapeHtml(p.ownerEmail || '—')}</span>
            </div>
            ${canManage ? `
              <div class="card-actions">
                <button class="small-btn" onclick="openProjectModal(${p.id})">Edit</button>
                <button class="small-btn" onclick="openTaskModal(null, ${p.id})">＋ Assign Task</button>
                <button class="small-btn danger" onclick="removeProject(${p.id})">Delete</button>
              </div>
            ` : ''}
          </article>
        `;
      }).join('')
    : '<div class="empty">No projects yet.</div>';
}

function openProjectModal(projectId = null) {
  document.getElementById('projectMessage').textContent = '';
  const editIdEl = document.getElementById('editProjectId');
  const titleEl = document.getElementById('projectModalTitle');
  const btnEl = document.getElementById('projectSubmitBtn');

  if (projectId) {
    const p = state.projects.find(x => x.id === projectId);
    if (!p) return;
    editIdEl.value = p.id;
    titleEl.textContent = 'Edit project';
    btnEl.textContent = 'Save Project';
    document.getElementById('projectName').value = p.name || '';
    document.getElementById('projectDescription').value = p.description || '';
    document.getElementById('startDate').value = p.startDate || '';
    document.getElementById('endDate').value = p.endDate || '';
    document.getElementById('projectStatus').value = p.status || 'PLANNED';
  } else {
    editIdEl.value = '';
    titleEl.textContent = 'Create a new project';
    btnEl.textContent = 'Create Project';
    document.getElementById('projectName').value = '';
    document.getElementById('projectDescription').value = '';
    document.getElementById('startDate').value = '';
    document.getElementById('endDate').value = '';
    document.getElementById('projectStatus').value = 'PLANNED';
  }
  document.getElementById('projectModal').classList.remove('hidden');
}

function closeProjectModal() {
  document.getElementById('projectModal').classList.add('hidden');
}

async function saveProject(e) {
  e.preventDefault();
  const msg = document.getElementById('projectMessage');
  msg.textContent = '';
  const id = document.getElementById('editProjectId').value;
  const payload = {
    name: document.getElementById('projectName').value,
    description: document.getElementById('projectDescription').value,
    startDate: document.getElementById('startDate').value,
    endDate: document.getElementById('endDate').value,
    status: document.getElementById('projectStatus').value
  };
  try {
    if (id) {
      await api('/projects/' + id, { method: 'PUT', body: JSON.stringify(payload) });
      showToast('Project updated successfully.');
    } else {
      await api('/projects', { method: 'POST', body: JSON.stringify(payload) });
      showToast('Project created successfully.');
    }
    closeProjectModal();
    await loadAll();
  } catch (err) {
    msg.textContent = err.message;
  }
}

async function removeProject(id) {
  if (!confirm('Delete this project and all of its tasks?')) return;
  try {
    const res = await api('/projects/' + id, { method: 'DELETE' });
    showToast(res.message || 'Project deleted successfully.');
    await loadAll();
  } catch (err) {
    showToast(err.message, true);
  }
}

// --- Progress Reports & Team Overview ---

function renderProgressReports() {
  const el = document.getElementById('progressReportsGrid');
  const projReports = state.reports.projects || [];
  const d = state.dashboard;

  const projectBarsHtml = projReports.length
    ? projReports.map(p => renderBarRow(`${p.name} (${p.completedTasks} of ${p.totalTasks} done)`, p.progressPercent, 100, 'green')).join('')
    : '<p class="muted">Create a project and assign tasks to see progress charts here.</p>';

  const totalTasks = d.totalTasks || 0;
  const statusBarsHtml = `
    ${renderBarRow('Completed', d.completedTasks || 0, totalTasks, 'green')}
    ${renderBarRow('In Progress', d.inProgressTasks || 0, totalTasks, 'blue')}
    ${renderBarRow('To Do', d.pendingTasks || 0, totalTasks, 'amber')}
  `;

  el.innerHTML = `
    <article class="chart-card">
      <h3>Project Completion</h3>
      ${projectBarsHtml}
    </article>
    <article class="chart-card">
      <h3>Overall Task Breakdown</h3>
      ${statusBarsHtml}
    </article>
  `;
}

function renderTeamOverview() {
  const tbody = document.getElementById('teamTableBody');
  const members = state.reports.members || [];
  tbody.innerHTML = members.length
    ? members.map(m => `
      <tr>
        <td class="cell-title">${escapeHtml(m.name)} <span class="${rolePillClass(m.role)}">${escapeHtml(friendly(m.role))}</span></td>
        <td>${escapeHtml(m.email)}</td>
        <td>${m.assignedTasks}</td>
        <td>${m.completedTasks}</td>
        <td>${m.inProgressTasks}</td>
        <td style="min-width:170px">
          <div class="bar-label"><span>${m.completionRate}%</span><small>${m.completedTasks}/${m.assignedTasks}</small></div>
          <div class="progress-track"><div class="progress-fill green" style="width:${m.completionRate}%"></div></div>
        </td>
      </tr>
    `).join('')
    : '<tr><td colspan="6" class="empty">No team members found.</td></tr>';
}

// --- Tasks ---

function priorityPillClass(priority) {
  if (priority === 'HIGH') return 'pill red';
  if (priority === 'LOW') return 'pill green';
  return 'pill amber';
}

function renderTasks() {
  const tbody = document.getElementById('taskTableBody');
  const canManage = ['ADMIN', 'PROJECT_MANAGER'].includes(state.me.role);
  const projectMap = new Map(state.projects.map(p => [p.id, p.name]));

  tbody.innerHTML = state.tasks.length
    ? state.tasks.map(t => `
      <tr>
        <td>
          <div class="cell-title">${escapeHtml(t.title)}</div>
          <div class="cell-sub">${escapeHtml(t.description || 'No description')}</div>
        </td>
        <td>${escapeHtml(projectMap.get(t.projectId) || `Project #${t.projectId}`)}</td>
        <td>${escapeHtml(t.assignedTo || 'Unassigned')}</td>
        <td><span class="${priorityPillClass(t.priority)}">${escapeHtml(friendly(t.priority || 'MEDIUM'))}</span></td>
        <td>${escapeHtml(t.deadline || 'Not set')}</td>
        <td>
          <select aria-label="Task status" onchange="changeTaskStatus(${t.id}, this.value)">
            <option value="TODO" ${t.status === 'TODO' ? 'selected' : ''}>To Do</option>
            <option value="IN_PROGRESS" ${t.status === 'IN_PROGRESS' ? 'selected' : ''}>In Progress</option>
            <option value="COMPLETED" ${t.status === 'COMPLETED' ? 'selected' : ''}>Completed</option>
          </select>
        </td>
        ${canManage ? `
          <td class="right">
            <div class="action-group">
              <button class="small-btn" onclick="openTaskModal(${t.id})">Edit</button>
              <button class="small-btn danger" onclick="removeTask(${t.id})">Delete</button>
            </div>
          </td>
        ` : ''}
      </tr>
    `).join('')
    : `<tr><td colspan="${canManage ? 7 : 6}" class="empty">No tasks assigned yet.</td></tr>`;
}

function fillProjectAndAssigneeSelects(preselectProjectId = null, preselectEmail = null) {
  const projSelect = document.getElementById('taskProjectId');
  projSelect.innerHTML = state.projects.length
    ? state.projects.map(p => `<option value="${p.id}">${escapeHtml(p.name)}</option>`).join('')
    : '<option value="">Create a project first</option>';
  if (preselectProjectId) projSelect.value = String(preselectProjectId);

  const userSelect = document.getElementById('assignedTo');
  const assignable = state.users.filter(u => u.role === 'TEAM_MEMBER' || u.role === 'PROJECT_MANAGER');
  userSelect.innerHTML = assignable.length
    ? assignable.map(u => `<option value="${escapeHtml(u.email)}">${escapeHtml(u.name)} (${escapeHtml(u.email)})</option>`).join('')
    : `<option value="${escapeHtml(state.me.email)}">${escapeHtml(state.me.name)}</option>`;
  if (preselectEmail) userSelect.value = preselectEmail;
}

function openTaskModal(taskId = null, preselectProjectId = null) {
  document.getElementById('taskMessage').textContent = '';
  const editIdEl = document.getElementById('editTaskId');
  const titleEl = document.getElementById('taskModalTitle');
  const btnEl = document.getElementById('taskSubmitBtn');
  const statusField = document.getElementById('taskStatusField');

  if (taskId) {
    const t = state.tasks.find(x => x.id === taskId);
    if (!t) return;
    fillProjectAndAssigneeSelects(t.projectId, t.assignedTo);
    editIdEl.value = t.id;
    titleEl.textContent = 'Edit task';
    btnEl.textContent = 'Save Task';
    statusField.classList.remove('hidden');
    document.getElementById('taskTitle').value = t.title || '';
    document.getElementById('taskDescription').value = t.description || '';
    document.getElementById('priority').value = t.priority || 'MEDIUM';
    document.getElementById('deadline').value = t.deadline || '';
    document.getElementById('taskStatusSelect').value = t.status || 'TODO';
  } else {
    fillProjectAndAssigneeSelects(preselectProjectId, null);
    editIdEl.value = '';
    titleEl.textContent = 'Assign a task';
    btnEl.textContent = 'Assign Task';
    statusField.classList.add('hidden');
    document.getElementById('taskTitle').value = '';
    document.getElementById('taskDescription').value = '';
    document.getElementById('priority').value = state.settings.defaultTaskPriority || 'MEDIUM';
    document.getElementById('deadline').value = '';
  }
  document.getElementById('taskModal').classList.remove('hidden');
}

function closeTaskModal() {
  document.getElementById('taskModal').classList.add('hidden');
}

async function saveTask(e) {
  e.preventDefault();
  const msg = document.getElementById('taskMessage');
  msg.textContent = '';
  const id = document.getElementById('editTaskId').value;
  const payload = {
    title: document.getElementById('taskTitle').value,
    description: document.getElementById('taskDescription').value,
    projectId: Number(document.getElementById('taskProjectId').value),
    assignedTo: document.getElementById('assignedTo').value,
    priority: document.getElementById('priority').value,
    deadline: document.getElementById('deadline').value,
    status: id ? document.getElementById('taskStatusSelect').value : 'TODO'
  };
  try {
    if (id) {
      await api('/tasks/' + id, { method: 'PUT', body: JSON.stringify(payload) });
      showToast('Task updated successfully.');
    } else {
      await api('/tasks', { method: 'POST', body: JSON.stringify(payload) });
      showToast('Task assigned successfully.');
    }
    closeTaskModal();
    await loadAll();
  } catch (err) {
    msg.textContent = err.message;
  }
}

async function changeTaskStatus(id, status) {
  try {
    const t = state.tasks.find(x => x.id === id);
    if (!t) return;
    await api('/tasks/' + id, { method: 'PUT', body: JSON.stringify({ ...t, status }) });
    showToast(`Task marked as "${friendly(status)}".`);
    await loadAll();
  } catch (err) {
    showToast(err.message, true);
  }
}

async function removeTask(id) {
  if (!confirm('Are you sure you want to delete this task?')) return;
  try {
    const res = await api('/tasks/' + id, { method: 'DELETE' });
    showToast(res.message || 'Task deleted successfully.');
    await loadAll();
  } catch (err) {
    showToast(err.message, true);
  }
}

// --- Activity Feed, Profile & Settings ---

function renderActivityHtml(items) {
  return items.length
    ? items.map(a => `
      <div class="activity-item">
        <div>
          <span class="pill">${escapeHtml(friendly(a.action))}</span>
          <p>${escapeHtml(a.message)}</p>
        </div>
        <span class="activity-time">${escapeHtml((a.createdAt || '').replace('T', ' ').slice(0, 16))}</span>
      </div>
    `).join('')
    : '<div class="empty">No recent activity yet.</div>';
}

function renderActivityFeed() {
  document.getElementById('activityFeed').innerHTML = renderActivityHtml(state.activities);
  document.getElementById('overviewActivity').innerHTML = renderActivityHtml(state.activities.slice(0, 4));
}

function fillProfileForm() {
  document.getElementById('profileName').value = state.me.name || '';
  document.getElementById('profileEmail').value = state.me.email || '';
  document.getElementById('profilePassword').value = '';
}

async function updateProfile(e) {
  e.preventDefault();
  const msgEl = document.getElementById('profileMessage');
  msgEl.classList.remove('error');
  msgEl.textContent = '';
  try {
    const res = await api('/me', {
      method: 'PUT',
      body: JSON.stringify({
        name: document.getElementById('profileName').value,
        email: document.getElementById('profileEmail').value,
        password: document.getElementById('profilePassword').value
      })
    });
    msgEl.textContent = res.message || 'Profile updated successfully.';
    showToast(res.message || 'Profile updated successfully.');
    await loadAll();
  } catch (err) {
    msgEl.classList.add('error');
    msgEl.textContent = err.message;
  }
}

function fillSettingsForm() {
  const s = state.settings;
  document.getElementById('settingSiteName').value = s.siteName || 'ProjectPilot';
  document.getElementById('settingTeamName').value = s.teamName || 'The Semicolons';
  document.getElementById('settingAllowRegistration').value = s.allowRegistration || 'true';
  document.getElementById('settingDefaultPriority').value = s.defaultTaskPriority || 'MEDIUM';
  document.getElementById('settingNotice').value = s.maintenanceNotice || '';
}

async function saveSettings(e) {
  e.preventDefault();
  const msgEl = document.getElementById('settingsMessage');
  msgEl.classList.remove('error');
  msgEl.textContent = '';
  try {
    const res = await api('/settings', {
      method: 'PUT',
      body: JSON.stringify({
        siteName: document.getElementById('settingSiteName').value,
        teamName: document.getElementById('settingTeamName').value,
        allowRegistration: document.getElementById('settingAllowRegistration').value,
        defaultTaskPriority: document.getElementById('settingDefaultPriority').value,
        maintenanceNotice: document.getElementById('settingNotice').value
      })
    });
    msgEl.textContent = res.message || 'System settings updated successfully.';
    showToast(res.message || 'System settings updated successfully.');
    await loadAll();
  } catch (err) {
    msgEl.classList.add('error');
    msgEl.textContent = err.message;
  }
}

window.addEventListener('DOMContentLoaded', async () => {
  if (location.pathname.endsWith('dashboard.html')) {
    await loadAll();
  } else {
    await initAuthPage();
  }
});
