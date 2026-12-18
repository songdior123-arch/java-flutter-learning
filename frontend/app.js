// ============================================
// 前端 JavaScript：调用后端 REST 接口
// ============================================
const BASE_URL = 'http://localhost:8080/api';

// ---------- 1. 后端连通性测试 ----------
document.getElementById('btnHello').addEventListener('click', async () => {
    const resultEl = document.getElementById('helloResult');
    resultEl.textContent = '（请求中...）';
    try {
        const resp = await fetch(`${BASE_URL}/hello`);
        const data = await resp.json();
        resultEl.textContent = JSON.stringify(data, null, 2);
    } catch (err) {
        resultEl.textContent = '❌ 请求失败：后端没启动？' + '\n' + err.message;
    }
});

// ---------- 2. 用户管理 CRUD ----------
async function loadUsers() {
    const tbody = document.getElementById('userList');
    try {
        const resp = await fetch(`${BASE_URL}/users`);
        const users = await resp.json();
        if (users.length === 0) {
            tbody.innerHTML = '<tr><td colspan="4" class="empty">（暂无用户）</td></tr>';
            return;
        }
        tbody.innerHTML = users.map(u => `
            <tr>
                <td>${u.id}</td>
                <td>${u.name}</td>
                <td>${u.age}</td>
                <td><button class="del-btn" data-id="${u.id}">🗑 删除</button></td>
            </tr>
        `).join('');

        // 给每个删除按钮绑定事件
        tbody.querySelectorAll('.del-btn').forEach(btn => {
            btn.addEventListener('click', () => deleteUser(btn.dataset.id));
        });
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="4" class="empty">❌ 加载失败：${err.message}</td></tr>`;
    }
}

async function addUser(name, age) {
    const resp = await fetch(`${BASE_URL}/users`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ name, age })
    });
    if (!resp.ok) throw new Error('HTTP ' + resp.status);
    await loadUsers();
}

async function deleteUser(id) {
    await fetch(`${BASE_URL}/users/${id}`, { method: 'DELETE' });
    await loadUsers();
}

// 新增用户表单提交
document.getElementById('userForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    const name = document.getElementById('userName').value.trim();
    const age = parseInt(document.getElementById('userAge').value, 10);
    if (!name || isNaN(age)) return;
    try {
        await addUser(name, age);
        document.getElementById('userName').value = '';
        document.getElementById('userAge').value = '';
    } catch (err) {
        alert('新增失败：' + err.message);
    }
});

// 页面加载时拉取一次用户列表
loadUsers();