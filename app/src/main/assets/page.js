(() => {
  if (window.top !== window || window.__volna) return;
  const say = m => { try { volna.postMessage(m); } catch (e) {} };
  const plain = () => /^\/(login|signup|tiktokstudio)/.test(location.pathname);
  const dress = () => {
    const root = document.head || document.documentElement;
    let s = document.getElementById('volna-css');
    if (plain()) { if (s) s.remove(); return; }
    if (root && !s) { s = document.createElement('style'); s.id = 'volna-css'; s.textContent = window.__volnaCss || ''; root.appendChild(s); }
  };
  let last = null, held = [];
  const videos = () => [...document.querySelectorAll('video')];
  const slide = v => { const a = v.closest('article'); return a ? a.id || a.dataset.scrollIndex || '' : location.pathname; };
  document.addEventListener('play', e => {
    if (!(e.target instanceof HTMLVideoElement)) return;
    const now = slide(e.target);
    if (last !== null && now !== last) say('slide');
    last = now; say('play');
  }, true);
  const rest = () => setTimeout(() => { if (!videos().some(v => !v.paused && !v.ended)) say('rest'); }, 250);
  document.addEventListener('pause', rest, true);
  document.addEventListener('emptied', rest, true);
  document.addEventListener('click', e => {
    if (!e.isTrusted) return;
    const marks = ['like-icon', 'comment-icon', 'favorite-icon', 'share-icon', 'feed-follow'].map(n => `[data-e2e="${n}"]`).join();
    for (let x = e.target, i = 0; x instanceof Element && i < 5; x = x.parentElement, i++) {
      const got = x.matches(marks) ? [x] : [...x.querySelectorAll(marks)];
      if (got.length > 1) return;
      if (got.length === 1) return say(got[0].dataset.e2e === 'like-icon' ? 'heart' : 'tap');
    }
  }, true);
  window.__volna = {
    go(name, path) {
      const e = document.querySelector(`[data-e2e="${name}"]`), a = e && (e.closest('a') || e.querySelector('a') || e);
      if (a) a.click(); else location.assign(path);
    },
    hush() { held = videos().filter(v => !v.paused); held.forEach(v => v.pause()); },
    wake() { held.filter(v => v.isConnected).forEach(v => v.play().catch(() => {})); held = []; },
    dress
  };
  dress();
  document.addEventListener('DOMContentLoaded', dress);
  window.addEventListener('load', dress);
})();