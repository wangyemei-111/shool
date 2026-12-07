/* 全局工具：接口调用、登录态、提示
   三种身份各自独立的登录页与本地存储；一个浏览器同时只保留一个身份 */
const LOGIN_PAGE = { 1: '/student-login.html', 2: '/teacher-login.html', 3: '/admin-login.html' };
const HOME_PAGE  = { 1: '/student.html', 2: '/teacher.html', 3: '/admin.html' };

/* 当前页面使用的身份，由 requireLogin(role) 设定 */
let CURRENT = 0;

function tokenKey(role) { return 'eval.token.' + role; }
function userKey(role) { return 'eval.user.' + role; }

/* 本地存着的身份（兜底用：requireLogin 之前取值时） */
function storedRole() {
  for (const r of [1, 2, 3]) {
    if (localStorage.getItem(userKey(r))) return r;
  }
  return 0;
}

/* 真正生效的身份：页面声明的优先，其次才是本地残留 */
function activeRole() { return CURRENT || storedRole(); }

function readUser(role) {
  try { return JSON.parse(localStorage.getItem(userKey(role)) || 'null'); } catch (e) { return null; }
}

function getToken() {
  const r = activeRole();
  return r ? (localStorage.getItem(tokenKey(r)) || '') : '';
}

function getUser() {
  const r = activeRole();
  return r ? readUser(r) : null;
}

/* 登录成功：清掉其它身份的本地态（并让旧会话在服务端失效），保证只有一个身份在线 */
function saveLogin(data) {
  [1, 2, 3].forEach(r => {
    if (r === data.role) return;
    const old = localStorage.getItem(tokenKey(r));
    if (old) {
      fetch('/api/auth/logout', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'Authorization': 'Bearer ' + old }
      }).catch(() => {});
    }
    localStorage.removeItem(tokenKey(r));
    localStorage.removeItem(userKey(r));
  });
  localStorage.setItem(tokenKey(data.role), data.token);
  localStorage.setItem(userKey(data.role), JSON.stringify(data));
  CURRENT = data.role;
}

function clearLogin(role) {
  const r = role || activeRole();
  if (!r) return;
  localStorage.removeItem(tokenKey(r));
  localStorage.removeItem(userKey(r));
  if (CURRENT === r) CURRENT = 0;
}

/* 主动退出：先通知后端作废会话，再清本地 */
function logout(role) {
  const r = role || activeRole();
  const done = () => { clearLogin(r); location.href = LOGIN_PAGE[r] || '/index.html'; };
  api('/auth/logout', 'POST', null, { silent: true, role: r }).then(done).catch(done);
}

/* 被其他设备顶掉 / 登录失效：清本地并回对应登录页，带原因 */
function kickOut(role, msg) {
  clearLogin(role);
  location.href = (LOGIN_PAGE[role] || '/index.html') + '?msg=' + encodeURIComponent(msg || '登录已失效，请重新登录');
}

async function api(path, method = 'GET', body, opts) {
  const options = opts || {};
  const r = options.role || activeRole();
  const token = r ? (localStorage.getItem(tokenKey(r)) || '') : '';
  const res = await fetch('/api' + path, {
    method,
    headers: {
      'Content-Type': 'application/json',
      'Authorization': 'Bearer ' + token
    },
    body: body ? JSON.stringify(body) : undefined
  });

  if (res.status === 401) {
    let msg = '登录已失效，请重新登录';
    try { const j = await res.json(); if (j && j.msg) msg = j.msg; } catch (e) {}
    if (!options.silent) kickOut(r, msg);
    throw new Error(msg);
  }

  const json = await res.json();
  if (json.code !== 0) throw new Error(json.msg || '请求失败');
  return json.data;
}

function toast(msg, ms = 1800) {
  const el = document.createElement('div');
  el.className = 'toast';
  el.textContent = msg;
  document.body.appendChild(el);
  setTimeout(() => el.remove(), ms);
}

/* 页面进入时校验登录态：只认本页声明的身份，不会回弹到别的身份 */
function requireLogin(role) {
  const r = role || storedRole();
  const u = r ? readUser(r) : null;
  if (!u || !u.token || (role && u.role !== role)) {
    CURRENT = 0;
    location.href = LOGIN_PAGE[r] || '/index.html';
    return null;
  }
  CURRENT = r;
  return u;
}

function esc(s) {
  return String(s == null ? '' : s).replace(/[&<>"']/g, m => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  })[m]);
}

/* 从地址栏取提示并弹一下（被顶下线后跳转回来时用） */
function showQueryMsg() {
  const m = new URLSearchParams(location.search).get('msg');
  if (m) {
    setTimeout(() => toast(m, 2600), 200);
    history.replaceState(null, '', location.pathname);
  }
}