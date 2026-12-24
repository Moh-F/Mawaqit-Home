// Where the parts of the mosque page are on screen (share of the page, 0-1), read from the app's WebView.
const parts = { head: '.header', clock: '.center-time', next: '.next-prayer-bloc', sunrise: '.chourouk', jumua: '.joumouaa',
  prayers: '.prayers', p1: '.prayers > div:nth-child(1)', p5: '.prayers > div:nth-child(5)', logo: '.logo' };
(async () => {
  const tabs = await (await fetch('http://127.0.0.1:9222/json')).json();
  const ws = new WebSocket(tabs.find(t => t.type === 'page').webSocketDebuggerUrl);
  const js = `(()=>{const o={vw:innerWidth,vh:innerHeight};const p=${JSON.stringify(parts)};for(const k in p){const e=document.querySelector(p[k]);if(!e)continue;
    const r=e.getBoundingClientRect();o[k]=[r.left/innerWidth,r.top/innerHeight,r.right/innerWidth,r.bottom/innerHeight].map(v=>+v.toFixed(3));}return JSON.stringify(o)})()`;
  ws.onopen = () => ws.send(JSON.stringify({ id: 1, method: 'Runtime.evaluate', params: { expression: js } }));
  ws.onmessage = m => { console.log(JSON.parse(m.data).result.result.value); process.exit(0); };
})().catch(e => { console.error(String(e)); process.exit(1); });
