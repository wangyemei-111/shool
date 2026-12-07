// 用 Node 的 vm 加载 app.js，桩掉 localStorage / location / fetch，验证“单身份”逻辑
const fs = require('fs');
const vm = require('vm');

const code = fs.readFileSync('E:/代码/student-eval/src/main/resources/static/app.js', 'utf8');

const store = new Map();
const calls = [];

const sandbox = {
  console,
  localStorage: {
    getItem: k => (store.has(k) ? store.get(k) : null),
    setItem: (k, v) => store.set(k, String(v)),
    removeItem: k => store.delete(k),
  },
  location: { href: '', pathname: '/x.html', search: '' },
  history: { replaceState: () => {} },
  document: {
    createElement: () => ({ remove() {} }),
    body: { appendChild() {} },
  },
  setTimeout: (fn) => { fn(); return 0; },
  URLSearchParams,
  encodeURIComponent,
  fetch: (url, opt) => {
    calls.push({ url, auth: opt && opt.headers ? opt.headers['Authorization'] : null, method: (opt && opt.method) || 'GET' });
    return Promise.resolve({ status: 200, json: () => Promise.resolve({ code: 0, msg: 'ok', data: {} }) });
  },
};
sandbox.window = sandbox;
sandbox.globalThis = sandbox;

vm.createContext(sandbox);
vm.runInContext(code, sandbox);

const {
  saveLogin, requireLogin, getUser, getToken, logout, api, storedRole, clearLogin
} = sandbox;

const student = { token: 'TK_S', role: 1, name: '张诗雨', username: '26001', classId: 1 };
const teacher = { token: 'TK_T', role: 2, name: '陈佳乐', username: 'T01' };
const admin   = { token: 'TK_A', role: 3, name: '教务管理员', username: 'admin' };

let pass = 0, fail = 0;
function check(name, cond, extra) {
  if (cond) { pass++; console.log('PASS  ' + name); }
  else { fail++; console.log('FAIL  ' + name + (extra ? '  -> ' + extra : '')); }
}

(async () => {
  // 1. 空存储进教师页：应去教师登录页
  sandbox.location.href = '';
  let u = requireLogin(2);
  check('空存储访问教师页被送到教师登录页', u === null && sandbox.location.href === '/teacher-login.html', sandbox.location.href);

  // 2. 学生登录
  sandbox.location.href = '';
  saveLogin(student);
  check('学生登录后 token 正确', getToken() === 'TK_S');
  u = requireLogin(1);
  check('学生页放行', u && u.username === '26001');

  // 3. 同一浏览器再登录教师（旧 bug 的回弹点）
  calls.length = 0;
  saveLogin(teacher);
  check('切到教师后 getUser 是教师', getUser().role === 2 && getUser().username === 'T01', JSON.stringify(getUser()));
  check('学生的本地登录态已清掉', !store.has('eval.user.1') && !store.has('eval.token.1'));
  check('旧学生会话被服务端注销', calls.length === 1 && calls[0].auth === 'Bearer TK_S' && calls[0].url === '/api/auth/logout', JSON.stringify(calls));

  // 4. 进教师页不被弹回学生页
  sandbox.location.href = '';
  u = requireLogin(2);
  check('教师页正常放行，未被弹回学生页', u && u.role === 2 && sandbox.location.href === '', 'href=' + sandbox.location.href);

  // 5. 教师身份下打开学生页：送到学生登录页，而不是静默冒充
  sandbox.location.href = '';
  u = requireLogin(1);
  check('教师身份访问学生页 → 学生登录页', u === null && sandbox.location.href === '/student-login.html', sandbox.location.href);

  // 6. 教务登录顶掉教师
  calls.length = 0;
  saveLogin(admin);
  check('教务登录后只剩教务态', getUser().role === 3 && !store.has('eval.user.2'));
  check('教师会话被注销', calls.length === 1 && calls[0].auth === 'Bearer TK_T');

  // 7. api 带的是当前身份的 token
  calls.length = 0;
  await api('/admin/overview');
  check('api 使用教务 token', calls.length === 1 && calls[0].auth === 'Bearer TK_A');

  // 8. logout 退的是当前身份
  calls.length = 0;
  sandbox.location.href = '';
  await logout();
  await new Promise(r => setImmediate(r));
  check('logout 退教务并回教务登录页', calls[0].auth === 'Bearer TK_A' && sandbox.location.href === '/admin-login.html', JSON.stringify([calls[0], sandbox.location.href]));
  check('退出后本地已清空', !store.has('eval.user.3') && !store.has('eval.token.3'));

  console.log('\n通过 ' + pass + ' 项，失败 ' + fail + ' 项');
  process.exit(fail ? 1 : 0);
})();