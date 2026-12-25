// 用 CDP 验证飘窗页面：点击"开始飘"，检查 DOM 状态 + 网络请求 + 飘窗位置是否变化
const fs = require('fs');

async function main() {
  const target = await fetch('http://127.0.0.1:9223/json/new?about:blank', {
    method: 'PUT',
  }).then((r) => r.json());

  const ws = new WebSocket(target.webSocketDebuggerUrl);
  let seq = 0;
  const pending = new Map();
  const logs = [];

  ws.onmessage = (ev) => {
    const msg = JSON.parse(ev.data);
    if (msg.id && pending.has(msg.id)) {
      pending.get(msg.id)(msg.result);
      pending.delete(msg.id);
      return;
    }
    if (msg.method === 'Runtime.consoleAPICalled') {
      logs.push('[console] ' + msg.params.args.map((a) => a.value ?? a.description ?? '').join(' '));
    } else if (msg.method === 'Runtime.exceptionThrown') {
      const d = msg.params.exceptionDetails;
      logs.push('[JS异常] ' + (d.exception?.description || d.text));
    } else if (msg.method === 'Network.requestWillBeSent' && msg.params.request.url.includes('/api/floating')) {
      logs.push('[请求] ' + msg.params.request.method + ' ' + msg.params.request.url.split('/api')[1]);
    } else if (msg.method === 'Network.responseReceived' && msg.params.response.url.includes('/api/floating')) {
      logs.push('[响应] ' + msg.params.response.status + ' ' + msg.params.response.url.split('/api')[1]);
    } else if (msg.method === 'Network.loadingFailed' && msg.params.type !== 'Image') {
      logs.push('[失败] ' + msg.params.type + ' ' + msg.params.errorText);
    }
  };

  const send = (method, params = {}) =>
    new Promise((resolve) => {
      const id = ++seq;
      pending.set(id, resolve);
      ws.send(JSON.stringify({ id, method, params }));
    });

  const evaluate = async (expr) => {
    const r = await send('Runtime.evaluate', { expression: expr, returnByValue: true, awaitPromise: true });
    return r?.result?.value;
  };

  await new Promise((resolve) => (ws.onopen = resolve));
  await send('Runtime.enable');
  await send('Network.enable');
  await send('Page.enable');
  await send('Page.navigate', { url: 'http://localhost:8080/frontend/floating.html' });
  await new Promise((r) => setTimeout(r, 3500));

  // 页面初始状态
  const initial = await evaluate(`JSON.stringify({
    title: document.querySelector('h1')?.textContent,
    bigRemain: document.getElementById('bigRemain')?.textContent,
    startBtnDisabled: document.getElementById('startBtn')?.disabled,
    floatDisplay: getComputedStyle(document.getElementById('floatBox')).display
  })`);
  logs.push('[初始状态] ' + initial);

  // 设置 8 秒并点击开始
  await evaluate(`document.getElementById('durationInput').value = 8; document.getElementById('startBtn').click(); true`);
  await new Promise((r) => setTimeout(r, 2000));

  const afterStart = await evaluate(`JSON.stringify({
    bigRemain: document.getElementById('bigRemain')?.textContent,
    ttlText: document.getElementById('ttlText')?.textContent,
    totalText: document.getElementById('totalText')?.textContent,
    startBtnDisabled: document.getElementById('startBtn')?.disabled,
    stopBtnDisabled: document.getElementById('stopBtn')?.disabled,
    floatDisplay: getComputedStyle(document.getElementById('floatBox')).display,
    floatTransform: document.getElementById('floatBox')?.style.transform,
    floatCount: document.getElementById('floatCount')?.textContent,
    progressWidth: document.getElementById('progressFill')?.style.width
  })`);
  logs.push('[点击开始后] ' + afterStart);

  // 观察飘窗是否真的在动（间隔 1.2 秒对比两次位置）
  const pos1 = await evaluate(`document.getElementById('floatBox').style.transform`);
  await new Promise((r) => setTimeout(r, 1200));
  const pos2 = await evaluate(`document.getElementById('floatBox').style.transform`);
  logs.push('[飘窗位置变化] ' + pos1 + '  →  ' + pos2 + '  移动了吗: ' + (pos1 !== pos2));

  // 等剩余时间耗尽
  await new Promise((r) => setTimeout(r, 6000));
  const afterExpire = await evaluate(`JSON.stringify({
    bigRemain: document.getElementById('bigRemain')?.textContent,
    ttlText: document.getElementById('ttlText')?.textContent,
    floatDisplay: getComputedStyle(document.getElementById('floatBox')).display,
    startBtnDisabled: document.getElementById('startBtn')?.disabled,
    stopBtnDisabled: document.getElementById('stopBtn')?.disabled
  })`);
  logs.push('[过期后] ' + afterExpire);

  const shot = await send('Page.captureScreenshot', { format: 'png' });
  fs.writeFileSync('D:/workbuddy/2026-12-17-18-12-27/flutter_app/.screenshots/floating2.png', Buffer.from(shot.data, 'base64'));

  console.log(logs.join('\n'));
  ws.close();
  process.exit(0);
}

main().catch((e) => { console.error(e); process.exit(1); });
