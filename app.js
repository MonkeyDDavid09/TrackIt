/* TrackIt — a small offline movie & TV tracker. No account needed. */
'use strict';

const STORAGE_KEY = 'trackit.v1';
const DAY = 24 * 60 * 60 * 1000;

/* ---------- state ---------- */

function defaultState() {
  return { items: {}, custom: [] };
}

function loadState() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) return Object.assign(defaultState(), JSON.parse(raw));
  } catch (e) { /* ignore bad data */ }
  return defaultState();
}

let state = loadState();

function save() {
  try { localStorage.setItem(STORAGE_KEY, JSON.stringify(state)); } catch (e) {}
}

/* ---------- small helpers ---------- */

const esc = s => String(s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

function pad(n) { return n < 10 ? '0' + n : '' + n; }
function iso(d) { return d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate()); }
function today() { return iso(new Date()); }
function parseDate(s) { return new Date(s + 'T00:00:00'); }
function fmtDate(s) {
  const months = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
  const d = parseDate(s);
  const y = d.getFullYear();
  return d.getDate() + ' ' + months[d.getMonth()] + (y !== new Date().getFullYear() ? ' ' + y : '');
}
function daysBetween(a, b) { return Math.round((parseDate(b) - parseDate(a)) / DAY); }

function catalog() { return CATALOG.concat(state.custom); }
function byId(id) { return catalog().find(t => t.id === id); }
function entry(id) { return state.items[id] || null; }
function ensure(id) {
  if (!state.items[id]) {
    state.items[id] = { watchlist: false, favorite: false, rating: 0, watchedEps: {}, watched: false, watchedDate: null };
  }
  return state.items[id];
}
function isSingle(t) { return t.type === 'movie' || !t.seasons || !t.seasons.length; }
function inLibrary(id) {
  const it = entry(id);
  if (!it) return false;
  return !!(it.watchlist || it.favorite || it.watched || it.rating || Object.keys(it.watchedEps).length);
}

/* ---------- catalog logic ---------- */

function episodesOf(show) {
  const list = [];
  (show.seasons || []).forEach(s => {
    for (let e = 1; e <= s.eps; e++) {
      const d = parseDate(s.start);
      d.setDate(d.getDate() + (e - 1) * 7);
      list.push({ s: s.n, e, key: 's' + s.n + 'e' + e, date: iso(d) });
    }
  });
  return list;
}

function progress(id) {
  const t = byId(id), it = entry(id);
  if (!t || !it) return { watched: 0, total: 0 };
  if (isSingle(t)) return { watched: it.watched ? 1 : 0, total: 1 };
  const eps = episodesOf(t);
  return { watched: eps.filter(x => it.watchedEps[x.key]).length, total: eps.length, eps };
}

function upNext(id) {
  const t = byId(id), it = entry(id);
  if (!t || !it || isSingle(t)) return null;
  return episodesOf(t).find(x => !it.watchedEps[x.key]) || null;
}

/* ---------- views ---------- */

let showFilter = 'all';
let discoverFilter = 'all';
let discoverQuery = '';
let calRange = 60;

function viewShows() {
  const segs = [['all', 'All'], ['show', 'TV'], ['anime', 'Anime']];
  let html = '<div class="page-head"><div><h1>Shows</h1><div class="sub">Your next episodes, in one place.</div></div></div>';
  html += '<div class="seg">' + segs.map(([k, l]) =>
    `<button class="seg-btn${showFilter === k ? ' on' : ''}" data-act="seg" data-val="${k}">${l}</button>`).join('') + '</div>';

  const items = catalog().filter(t => !isSingle(t) || (t.type === 'show' || t.type === 'anime'))
    .filter(t => t.type !== 'movie')
    .filter(t => inLibrary(t.id))
    .filter(t => showFilter === 'all' || t.type === showFilter);

  items.sort((a, b) => {
    const ua = upNext(a.id), ub = upNext(b.id);
    if (ua && ub) return ua.date.localeCompare(ub.date);
    if (ua) return -1;
    if (ub) return 1;
    return a.title.localeCompare(b.title);
  });

  if (!items.length) {
    return html + `<div class="empty"><div class="empty-ico">📺</div><h3>No shows yet</h3>
      <p>Add shows from Discover. They will show up here with your next episode.</p>
      <a class="btn primary" href="#/discover">Go to Discover</a></div>`;
  }

  html += '<div class="list">';
  for (const t of items) {
    const p = progress(t.id), nxt = upNext(t.id);
    const pct = p.total ? Math.round(p.watched / p.total * 100) : 0;
    const nxtText = nxt
      ? (isSingle(t) ? '' : 'Up next: S' + nxt.s + ' E' + nxt.e + ' · ' + fmtDate(nxt.date))
      : (p.total ? 'All caught up 🎉' : '');
    html += `<a class="card" href="#/title/${t.id}">
      <div class="thumb" style="background:${t.color}">${t.icon || '📺'}</div>
      <div class="card-body">
        <div class="card-title">${esc(t.title)}</div>
        <div class="muted">${p.watched}/${p.total} episodes${t.favorite ? ' · ★' : ''}</div>
        <div class="bar"><span style="width:${pct}%"></span></div>
        ${nxtText ? `<div class="muted small">${nxtText}</div>` : ''}
      </div>
    </a>`;
  }
  return html + '</div>';
}

function viewMovies() {
  const movies = catalog().filter(t => t.type === 'movie');
  const wish = movies.filter(t => entry(t.id) && entry(t.id).watchlist && !entry(t.id).watched);
  const seen = movies.filter(t => entry(t.id) && entry(t.id).watched);
  let html = '<div class="page-head"><div><h1>Movies</h1><div class="sub">Your watchlist and the ones you saw.</div></div></div>';

  if (!wish.length && !seen.length) {
    return html + `<div class="empty"><div class="empty-ico">🎬</div><h3>No movies yet</h3>
      <p>Find a film in Discover and add it to your watchlist.</p>
      <a class="btn primary" href="#/discover">Go to Discover</a></div>`;
  }

  function movieCard(t) {
    const it = entry(t.id);
    return `<a class="card" href="#/title/${t.id}">
      <div class="thumb" style="background:${t.color}">${t.icon || '🎬'}</div>
      <div class="card-body">
        <div class="card-title">${esc(t.title)}</div>
        <div class="muted">${t.year}${t.runtime ? ' · ' + t.runtime + ' min' : ''}${it && it.rating ? ' · ★ ' + it.rating + '/10' : ''}</div>
        <div class="muted small">${it && it.watched && it.watchedDate ? 'Watched ' + fmtDate(it.watchedDate) : (t.release && t.release > today() ? 'Out ' + fmtDate(t.release) : (t.genres || []).join(', '))}</div>
      </div>
    </a>`;
  }

  if (wish.length) {
    html += '<div class="section-title">Watchlist</div><div class="list">' + wish.map(movieCard).join('') + '</div>';
  }
  if (seen.length) {
    html += '<div class="section-title">Watched</div><div class="list">' + seen.map(movieCard).join('') + '</div>';
  }
  return html;
}

function viewDiscover() {
  const segs = [['all', 'All'], ['show', 'TV'], ['anime', 'Anime'], ['movie', 'Movies']];
  let html = '<div class="page-head"><div><h1>Discover</h1><div class="sub">Search and add titles to your library.</div></div></div>';
  html += `<div class="search-row">
    <input id="q" type="search" placeholder="Search titles…" value="${esc(discoverQuery)}" autocomplete="off">
  </div>`;
  html += '<div class="chips">' + segs.map(([k, l]) =>
    `<button class="chip${discoverFilter === k ? ' on' : ''}" data-act="dseg" data-val="${k}">${l}</button>`).join('') + '</div>';

  const q = discoverQuery.trim().toLowerCase();
  const items = catalog()
    .filter(t => discoverFilter === 'all' || t.type === discoverFilter)
    .filter(t => !q || t.title.toLowerCase().includes(q) || (t.genres || []).join(' ').toLowerCase().includes(q))
    .sort((a, b) => a.title.localeCompare(b.title));

  if (items.length) {
    html += '<div class="list">';
    for (const t of items) {
      const added = inLibrary(t.id);
      html += `<div class="card">
        <a class="thumb" style="background:${t.color}" href="#/title/${t.id}">${t.icon || '🎬'}</a>
        <a class="card-body" href="#/title/${t.id}">
          <div class="card-title">${esc(t.title)}</div>
          <div class="muted">${t.year} · ${t.type === 'movie' ? 'Movie' : t.type === 'anime' ? 'Anime' : 'TV'}${(t.genres || []).length ? ' · ' + t.genres.join(', ') : ''}</div>
        </a>
        <button class="btn sm ${added ? 'good' : 'primary'}" data-act="add" data-id="${t.id}">${added ? '✓ Added' : '＋ Add'}</button>
      </div>`;
    }
    html += '</div>';
  } else {
    html += '<div class="empty"><div class="empty-ico">🔍</div><h3>No match</h3><p>Try another name. You can also add your own title below.</p></div>';
  }

  html += `<div class="section-title">Add your own title</div>
  <form class="form" id="custom-form">
    <input name="title" placeholder="Title" required maxlength="80">
    <div class="form-row">
      <select name="type">
        <option value="movie">Movie</option>
        <option value="show">TV show</option>
        <option value="anime">Anime</option>
      </select>
      <input name="year" type="number" placeholder="Year" min="1900" max="2100" required>
    </div>
    <button class="btn primary" type="submit">Add to library</button>
  </form>`;

  return html;
}

function viewCalendar() {
  const from = today();
  const until = iso(new Date(parseDate(from).getTime() + calRange * DAY));
  const rows = [];

  for (const t of catalog()) {
    const it = entry(t.id);
    if (!it || !inLibrary(t.id)) continue;
    if (isSingle(t)) {
      if (t.release && t.release >= from && t.release <= until) {
        rows.push({ date: t.release, id: t.id, text: '🎬 ' + t.title + ' — comes out' });
      }
    } else {
      for (const ep of episodesOf(t)) {
        if (it.watchedEps[ep.key]) continue;
        if (ep.date >= from && ep.date <= until) {
          rows.push({ date: ep.date, id: t.id, text: t.title + ' — S' + ep.s + ' E' + ep.e });
        }
      }
    }
  }
  rows.sort((a, b) => a.date.localeCompare(b.date));

  let html = '<div class="page-head"><div><h1>Calendar</h1><div class="sub">New episodes and releases for your library.</div></div></div>';
  html += `<div class="seg">
    <button class="seg-btn${calRange === 30 ? ' on' : ''}" data-act="cal" data-val="30">30 days</button>
    <button class="seg-btn${calRange === 60 ? ' on' : ''}" data-act="cal" data-val="60">60 days</button>
    <button class="seg-btn${calRange === 180 ? ' on' : ''}" data-act="cal" data-val="180">6 months</button>
  </div>`;

  if (!rows.length) {
    return html + `<div class="empty"><div class="empty-ico">📅</div><h3>Nothing coming up</h3>
      <p>Add shows and movies to your library. Their dates will show here.</p></div>`;
  }

  const groups = {};
  for (const r of rows) (groups[r.date] = groups[r.date] || []).push(r);
  html += '<div class="list">';
  for (const date of Object.keys(groups)) {
    const diff = daysBetween(from, date);
    const when = diff === 0 ? 'Today' : diff === 1 ? 'Tomorrow' : 'In ' + diff + ' days';
    html += `<div class="cal-group"><div class="cal-date">${fmtDate(date)} · ${when}</div><div class="list">`;
    for (const r of groups[date]) {
      html += `<a class="card" href="#/title/${r.id}">
        <div class="thumb" style="background:${byId(r.id).color}">${byId(r.id).icon || '🎬'}</div>
        <div class="card-body"><div class="card-title">${esc(r.text)}</div></div>
      </a>`;
    }
    html += '</div></div>';
  }
  return html + '</div>';
}

function viewStats() {
  let eps = 0, movies = 0, minutes = 0;
  const genreCount = {};
  const ratings = new Array(11).fill(0);
  let rated = 0, ratingSum = 0;

  for (const t of catalog()) {
    const it = entry(t.id);
    if (!it) continue;
    if (isSingle(t)) {
      if (it.watched) {
        movies++;
        minutes += t.runtime || 120;
        (t.genres || []).forEach(g => { genreCount[g] = (genreCount[g] || 0) + 1; });
      }
    } else {
      for (const ep of episodesOf(t)) {
        if (it.watchedEps[ep.key]) {
          eps++;
          minutes += 45;
          (t.genres || []).forEach(g => { genreCount[g] = (genreCount[g] || 0) + 1; });
        }
      }
    }
    if (it.rating) {
      rated++;
      ratingSum += it.rating;
      ratings[it.rating]++;
    }
  }

  const hours = Math.round(minutes / 60);
  const topGenres = Object.entries(genreCount).sort((a, b) => b[1] - a[1]).slice(0, 6);
  const maxG = topGenres.length ? topGenres[0][1] : 1;
  const maxR = Math.max(1, ...ratings);

  let html = '<div class="page-head"><div><h1>Stats</h1><div class="sub">Built from what you mark in your library.</div></div></div>';
  html += `<div class="stat-grid">
    <div class="stat"><div class="num">${eps}</div><div class="lbl">Episodes watched</div></div>
    <div class="stat"><div class="num">${movies}</div><div class="lbl">Movies watched</div></div>
    <div class="stat"><div class="num">${hours}h</div><div class="lbl">Time watched (est.)</div></div>
    <div class="stat"><div class="num">${rated ? (ratingSum / rated).toFixed(1) : '–'}</div><div class="lbl">Average rating</div></div>
  </div>`;

  html += '<div class="section-title">Top genres</div>';
  if (topGenres.length) {
    html += '<div class="hist">' + topGenres.map(([g, n]) =>
      `<div class="hist-row"><span class="hl">${esc(g)}</span><span class="bar"><span style="width:${Math.round(n / maxG * 100)}%"></span></span><span class="hv">${n}</span></div>`).join('') + '</div>';
  } else {
    html += '<div class="muted">Mark something watched to see your genres.</div>';
  }

  html += '<div class="section-title">Ratings you gave</div>';
  if (rated) {
    html += '<div class="hist">' + ratings.map((n, r) => r >= 1
      ? `<div class="hist-row"><span class="hl">${r}/10</span><span class="bar"><span style="width:${Math.round(n / maxR * 100)}%"></span></span><span class="hv">${n}</span></div>`
      : '').join('') + '</div>';
  } else {
    html += '<div class="muted">Rate a title to see this chart.</div>';
  }

  return html;
}

function rateSelect(id, current, act) {
  let html = `<select data-act="${act}" data-id="${id}"><option value="0">Rate…</option>`;
  for (let r = 1; r <= 10; r++) html += `<option value="${r}"${current === r ? ' selected' : ''}>${r}/10</option>`;
  return html + '</select>';
}

function viewTitle(id) {
  const t = byId(id);
  if (!t) return `<div class="empty"><h3>Title not found</h3><a class="btn primary" href="#/discover">Go to Discover</a></div>`;
  const it = entry(id) || { watchlist: false, favorite: false, rating: 0, watchedEps: {}, watched: false, watchedDate: null };
  const single = isSingle(t);
  const p = progress(id);

  let html = '<a class="back" href="javascript:history.back()">← Back</a>';
  html += `<div class="hero">
    <div class="thumb" style="background:${t.color}">${t.icon || '🎬'}</div>
    <div class="hero-info">
      <h1>${esc(t.title)}</h1>
      <div class="muted">${t.year} · ${single ? 'Movie' + (t.runtime ? ' · ' + t.runtime + ' min' : '') : (t.seasons.length + ' season' + (t.seasons.length > 1 ? 's' : ''))}${t.release ? ' · Out ' + fmtDate(t.release) : ''}</div>
      <div class="genres">${(t.genres || []).map(g => `<span class="genre">${esc(g)}</span>`).join('')}</div>
    </div>
  </div>`;
  if (t.overview) html += `<p class="overview">${esc(t.overview)}</p>`;

  html += `<div class="actions">`;
  if (single) {
    html += `<button class="btn ${it.watched ? 'good' : 'primary'}" data-act="movie-watched" data-id="${id}">${it.watched ? '✓ Watched' : 'Mark watched'}</button>`;
  }
  html += `<button class="btn ${it.watchlist ? 'good' : ''}" data-act="wl" data-id="${id}">${it.watchlist ? '✓ On watchlist' : '＋ Watchlist'}</button>`;
  html += `<button class="btn ${it.favorite ? 'good' : ''}" data-act="fav" data-id="${id}">${it.favorite ? '★ Favourite' : '☆ Favourite'}</button>`;
  html += `</div>`;

  html += `<div class="rate-row"><span class="muted">Your rating</span>${rateSelect(id, it.rating, 'rate')}</div>`;

  if (!single) {
    html += `<div class="progress-line">${p.watched}/${p.total} episodes watched · ${p.total ? Math.round(p.watched / p.total * 100) : 0}%</div>`;
    html += `<div class="seg"><button class="seg-btn on">Seasons</button></div>`;
    const openFirst = t.seasons.findIndex(s => {
      for (let e = 1; e <= s.eps; e++) if (!it.watchedEps['s' + s.n + 'e' + e]) return true;
      return false;
    });
    t.seasons.forEach((s, idx) => {
      let w = 0;
      for (let e = 1; e <= s.eps; e++) if (it.watchedEps['s' + s.n + 'e' + e]) w++;
      const all = w === s.eps;
      html += `<details class="season"${idx === (openFirst < 0 ? 0 : openFirst) ? ' open' : ''}>
        <summary>
          <span class="summary-left"><span>Season ${s.n}</span><span class="muted small">${w}/${s.eps} watched</span></span>
          <button class="btn sm ${all ? 'good' : ''}" data-act="season" data-id="${id}" data-season="${s.n}">${all ? '↺ Unmark all' : '✓ Mark season'}</button>
        </summary>`;
      for (let e = 1; e <= s.eps; e++) {
        const key = 's' + s.n + 'e' + e;
        const ep = it.watchedEps[key];
        const d = parseDate(s.start); d.setDate(d.getDate() + (e - 1) * 7);
        const date = iso(d);
        const future = date > today();
        html += `<label class="ep${ep ? ' done' : ''}">
          <input type="checkbox" data-act="ep" data-id="${id}" data-key="${key}"${ep ? ' checked' : ''}>
          <span class="ep-main">
            <span class="ep-label">S${s.n} E${e}${future ? ' · coming' : ''}</span>
            <span class="ep-date" style="display:block">${fmtDate(date)}${ep && ep.date ? ' · watched ' + fmtDate(ep.date) : ''}</span>
          </span>
          <select data-act="ep-rate" data-id="${id}" data-key="${key}"><option value="0">Rate</option>${[1,2,3,4,5,6,7,8,9,10].map(r => `<option value="${r}"${ep && ep.rating === r ? ' selected' : ''}>${r}</option>`).join('')}</select>
        </label>`;
      }
      html += '</details>';
    });
  }

  html += '<p class="note">Data is saved only on this device.</p>';
  return html;
}

function viewSettings() {
  return `<div class="page-head"><div><h1>Settings</h1><div class="sub">Your library stays on your device.</div></div></div>
  <div class="setting">
    <div><h3>Back up your library</h3><p>Download a JSON file with all your progress, ratings and lists.</p></div>
    <button class="btn sm" data-act="export">Export</button>
  </div>
  <div class="setting">
    <div><h3>Restore a backup</h3><p>Load a backup file made by TrackIt. This replaces the current data.</p></div>
    <label class="btn sm">Import<input type="file" id="import-file" accept="application/json,.json" hidden></label>
  </div>
  <div class="setting">
    <div><h3>Clear all data</h3><p>Remove every title, episode mark and rating from this device.</p></div>
    <button class="btn sm danger" data-act="clear">Clear</button>
  </div>
  <div class="setting">
    <div><h3>About TrackIt</h3><p>An offline movie and TV tracker. No account, no ads, no tracking. Sample catalog included for demo.</p></div>
  </div>
  <p class="note">TrackIt · works offline · v1.0.0</p>`;
}

/* ---------- router ---------- */

function parseHash() {
  const h = (location.hash || '#/shows').replace(/^#\/?/, '');
  const parts = h.split('/');
  return { route: parts[0] || 'shows', arg: parts[1] ? decodeURIComponent(parts[1]) : '' };
}

function render() {
  const { route, arg } = parseHash();
  const app = document.getElementById('app');
  let html = '';
  let tab = route;

  switch (route) {
    case 'shows': html = viewShows(); break;
    case 'movies': html = viewMovies(); break;
    case 'discover': html = viewDiscover(); break;
    case 'calendar': html = viewCalendar(); break;
    case 'stats': html = viewStats(); break;
    case 'settings': html = viewSettings(); break;
    case 'title': html = viewTitle(arg); tab = ''; break;
    default: html = viewShows(); tab = 'shows';
  }

  app.innerHTML = html;
  document.querySelectorAll('#tabbar a').forEach(a => {
    a.classList.toggle('on', a.dataset.tab === tab);
  });
  window.scrollTo(0, 0);
}

/* ---------- events ---------- */

document.addEventListener('click', (e) => {
  const el = e.target.closest('[data-act]');
  if (!el) return;
  const act = el.dataset.act;
  const id = el.dataset.id;

  if (act === 'seg') { showFilter = el.dataset.val; render(); return; }
  if (act === 'dseg') { discoverFilter = el.dataset.val; render(); return; }
  if (act === 'cal') { calRange = Number(el.dataset.val); render(); return; }

  if (act === 'add') {
    e.preventDefault();
    if (inLibrary(id)) {
      delete state.items[id];
    } else {
      ensure(id).watchlist = true;
    }
    save(); render(); return;
  }

  if (act === 'wl') { const it = ensure(id); it.watchlist = !it.watchlist; save(); render(); return; }
  if (act === 'fav') { const it = ensure(id); it.favorite = !it.favorite; save(); render(); return; }

  if (act === 'movie-watched') {
    const it = ensure(id);
    it.watched = !it.watched;
    it.watchedDate = it.watched ? today() : null;
    if (it.watched) it.watchlist = false;
    save(); render(); return;
  }

  if (act === 'ep') {
    e.preventDefault();
    const it = ensure(id);
    const key = el.dataset.key;
    if (el.checked) it.watchedEps[key] = { date: today() };
    else delete it.watchedEps[key];
    save(); render(); return;
  }

  if (act === 'season') {
    e.preventDefault();
    e.stopPropagation();
    const t = byId(id), it = ensure(id);
    const s = t.seasons.find(x => x.n === Number(el.dataset.season));
    let w = 0;
    for (let ep = 1; ep <= s.eps; ep++) if (it.watchedEps['s' + s.n + 'e' + ep]) w++;
    const all = w === s.eps;
    for (let ep = 1; ep <= s.eps; ep++) {
      const key = 's' + s.n + 'e' + ep;
      if (all) delete it.watchedEps[key];
      else if (!it.watchedEps[key]) it.watchedEps[key] = { date: today() };
    }
    save(); render(); return;
  }

  if (act === 'export') {
    const json = JSON.stringify(state, null, 2);
    const filename = 'trackit-backup-' + today() + '.json';
    if (window.TrackItAndroid && window.TrackItAndroid.exportBackup) {
      window.TrackItAndroid.exportBackup(json, filename);
      return;
    }
    const blob = new Blob([json], { type: 'application/json' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = filename;
    document.body.appendChild(a); a.click(); a.remove();
    setTimeout(() => URL.revokeObjectURL(a.href), 1000);
    return;
  }

  if (act === 'clear') {
    if (!confirm('Remove all TrackIt data from this device?')) return;
    state = defaultState();
    save(); render(); return;
  }
});

document.addEventListener('change', (e) => {
  const el = e.target;

  if (el.id === 'import-file' && el.files && el.files[0]) {
    const file = el.files[0];
    const reader = new FileReader();
    reader.onload = () => {
      try {
        const data = JSON.parse(reader.result);
        if (!data || typeof data !== 'object' || !data.items) throw new Error('bad file');
        state = Object.assign(defaultState(), data);
        save(); alert('Backup loaded.'); render();
      } catch (err) {
        alert('Could not read that file. Please pick a TrackIt backup.');
      }
    };
    reader.readAsText(file);
    return;
  }

  const act = el.dataset.act;
  if (!act) return;
  const id = el.dataset.id;
  const it = ensure(id);

  if (act === 'rate') { it.rating = Number(el.value) || 0; save(); render(); return; }
  if (act === 'ep-rate') {
    const key = el.dataset.key;
    if (el.value === '0') {
      if (it.watchedEps[key]) delete it.watchedEps[key].rating;
    } else {
      if (!it.watchedEps[key]) it.watchedEps[key] = { date: today() };
      it.watchedEps[key].rating = Number(el.value);
    }
    save(); render(); return;
  }
});

document.addEventListener('submit', (e) => {
  if (e.target.id !== 'custom-form') return;
  e.preventDefault();
  const f = e.target;
  const title = f.title.value.trim();
  const year = Number(f.year.value);
  if (!title) return;
  const id = 'custom-' + Date.now();
  const colors = ['#4a3a6b', '#2a5a4a', '#6b3a3a', '#3a4a6b', '#6b5a2a'];
  const color = colors[Math.floor(Math.random() * colors.length)];
  state.custom.push({
    id, type: f.type.value, title, year,
    genres: [], color, icon: f.type.value === 'movie' ? '🎬' : '📺',
    overview: 'Added by you.', seasons: []
  });
  ensure(id).watchlist = true;
  save();
  f.reset();
  render();
  alert('Added "' + title + '" to your library.');
});

document.addEventListener('input', (e) => {
  if (e.target.id === 'q') {
    discoverQuery = e.target.value;
    const pos = e.target.selectionStart;
    render();
    const q = document.getElementById('q');
    if (q) { q.focus(); try { q.setSelectionRange(pos, pos); } catch (err) {} }
  }
});

window.addEventListener('hashchange', render);

/* ---------- start ---------- */

if (!location.hash) location.hash = '#/shows';
render();

if ('serviceWorker' in navigator) {
  window.addEventListener('load', () => {
    navigator.serviceWorker.register('sw.js').catch(() => {});
  });
}
