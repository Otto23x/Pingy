/* Pingy · service worker
   Scopo: aprire l'app anche senza rete.
   - La pagina segue la regola "prima la rete": con la connessione arriva sempre la
     versione pubblicata e la copia salvata serve solo offline o con rete lentissima.
     Così una versione vecchia non resta mai bloccata, il problema che in passato
     faceva fallire l'installazione su Android.
   - I caratteri di Google Fonts vengono conservati alla prima apertura.
   - Tutto il resto (Gemini, Drive, Google Identity) passa direttamente alla rete.
   Sullo stesso indirizzo github.io vivono anche altre app: qui si toccano solo le
   cache il cui nome inizia con "pingy-". */
const VERSION = 'pingy-v3.1.0';
const PAGE = './index.html';
const FONT_HOSTS = ['fonts.googleapis.com', 'fonts.gstatic.com'];
const NET_TIMEOUT_MS = 4000;

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(VERSION)
      .then((cache) => cache.add(new Request(PAGE, { cache: 'reload' })))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(
        keys.filter((k) => k.startsWith('pingy-') && k !== VERSION).map((k) => caches.delete(k))
      ))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  const req = event.request;
  if (req.method !== 'GET') return;
  const url = new URL(req.url);
  if (req.mode === 'navigate' && url.origin === self.location.origin) {
    event.respondWith(page(req));
    return;
  }
  if (FONT_HOSTS.includes(url.hostname)) {
    event.respondWith(font(req));
  }
});

function withTimeout(promise, ms) {
  return new Promise((resolve, reject) => {
    const t = setTimeout(() => reject(new Error('timeout')), ms);
    promise.then(
      (v) => { clearTimeout(t); resolve(v); },
      (e) => { clearTimeout(t); reject(e); }
    );
  });
}

async function page(req) {
  const cache = await caches.open(VERSION);
  const net = fetch(req).then((res) => {
    if (res.ok && res.type === 'basic') cache.put(PAGE, res.clone());
    return res;
  });
  net.catch(() => {});
  try {
    return await withTimeout(net, NET_TIMEOUT_MS);
  } catch (err) {
    const hit = await cache.match(PAGE);
    if (hit) return hit;
    return net;
  }
}

async function font(req) {
  const cache = await caches.open(VERSION);
  const hit = await cache.match(req);
  if (hit) return hit;
  const res = await fetch(req);
  if (res.ok || res.type === 'opaque') cache.put(req, res.clone());
  return res;
}
