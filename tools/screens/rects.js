// Where the parts of the mosque page are on screen (share of the page, 0-1), read from the app's WebView.
const parts = { head: '.header', clock: '.center-time', next: '.next-prayer-bloc', sunrise: '.chourouk', jumua: '.joumouaa',
  prayers: '.prayers', p1: '.prayers > div:nth-child(1)', p5: '.prayers > div:nth-child(5)', logo: '.logo' };
// With an argument (adhan, iqama, hadith) it shows that view of the page instead, as the page does at that time.
const views = { adhan: '.adhan-flash', iqama: '.main-iqama-countdown', hadith: '.random-hadith' };
const view = views[process.argv[2]];
(async () => {
  const tabs = await (await fetch('http://127.0.0.1:9222/json')).json();
  const ws = new WebSocket(tabs.find(t => t.type === 'page').webSocketDebuggerUrl);
  const js = `(()=>{const o={vw:innerWidth,vh:innerHeight};const p=${JSON.stringify(parts)};for(const k in p){const e=document.querySelector(p[k]);if(!e)continue;
    const r=e.getBoundingClientRect();o[k]=[r.left/innerWidth,r.top/innerHeight,r.right/innerWidth,r.bottom/innerHeight].map(v=>+v.toFixed(3));}return JSON.stringify(o)})()`;
  const show = `(()=>{const all=${JSON.stringify(Object.values(views))},e=document.querySelector('${view}');if(!e)return 'no ${view}';
    const kids=e.parentElement===document.querySelector('.top-content')?[...e.parentElement.children]:[];
    const before=[e,...kids].map(x=>x.className+' '+getComputedStyle(x).display).join(' | ');
    all.forEach(s=>{const x=document.querySelector(s);if(x)x.classList.add('hidden')});
    const c=document.querySelector('.top-content .content');if(c)c.classList.add('hidden');
    e.classList.remove('hidden');
    if('${view}'==='.main-iqama-countdown'){const t=e.querySelector('.countdown');if(t&&!t.textContent.trim())t.textContent='04:59';}
    return before+' => '+getComputedStyle(e).display+' '+e.innerText.slice(0,80)+' content '+(c?getComputedStyle(c).display:'-')})()`;
  ws.onopen = () => ws.send(JSON.stringify({ id: 1, method: 'Runtime.evaluate', params: { expression: view ? show : js } }));
  ws.onmessage = m => { console.log(JSON.parse(m.data).result.result.value); process.exit(0); };
})().catch(e => { console.error(String(e)); process.exit(1); });
