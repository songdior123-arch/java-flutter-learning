// 用 Chrome DevTools 协议打开 Flutter 页面，等 9 秒后截图并打印控制台/网络日志
const fs = require('fs');

async function main() {
  const target = await fetch('http://127.0.0.1:9222/json/new?about:blank', {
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
      logs.push(
        '[console] ' +
          msg.params.args.map((a) => a.value ?? a.description ?? '').join(' ')
      );
    } else if (msg.method === 'Runtime.exceptionThrown') {
      const d = msg.params.exceptionDetails;
      logs.push('[exception] ' + (d.exception?.description || d.text));
    } else if (msg.method === 'Network.requestWillBeSent') {
      if (msg.params.request.url.includes('8080')) {
        logs.push('[req] ' + msg.params.request.method + ' ' + msg.params.request.url);
      }
    } else if (msg.method === 'Network.responseReceived') {
      if (msg.params.response.url.includes('8080')) {
        logs.push('[resp] ' + msg.params.response.status + ' ' + msg.params.response.url);
      }
    } else if (msg.method === 'Network.loadingFailed') {
      if (msg.params.type !== 'Image') {
        logs.push('[netfail] ' + msg.params.type + ' ' + msg.params.errorText);
      }
    }
  };

  const send = (method, params = {}) =>
    new Promise((resolve) => {
      const id = ++seq;
      pending.set(id, resolve);
      ws.send(JSON.stringify({ id, method, params }));
    });

  await new Promise((resolve) => (ws.onopen = resolve));
  await send('Runtime.enable');
  await send('Log.enable');
  await send('Network.enable');
  await send('Page.enable');
  await send('Page.navigate', { url: 'http://127.0.0.1:8081/' });

  await new Promise((resolve) => setTimeout(resolve, 9000));

  const shot = await send('Page.captureScreenshot', { format: 'png' });
  fs.writeFileSync(
    'D:/workbuddy/2026-12-17-18-12-27/flutter_app/.screenshots/home3.png',
    Buffer.from(shot.data, 'base64')
  );

  console.log(logs.join('\n') || '(no logs)');
  ws.close();
  process.exit(0);
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
