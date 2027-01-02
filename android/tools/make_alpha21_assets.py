#!/usr/bin/env python3
"""Alpha21 bundled asset pack generator (Rohit: smoothness + heavy size
filled with working power, no padding).

Builds REAL, wired assets into app/src/main/assets + res/font:
 - seed/seed.json + seed/posters/*.jpg + seed/backdrops/*.jpg
   TMDB trending/popular/top-rated/Indian/anime rails with local w500
   posters -> Home/Search paint instantly and offline, live data
   replaces them. Dominant colour + tiny placeholder per poster.
 - seed/search_index.json  offline instant search (popularity-ordered
   TMDB movies+shows, compact rows).
 - seed/boxoffice.json     TMDB budget/revenue snapshot for seed movies
   (fallback when live TMDB unreachable; labelled with snapshot date).
 - seed/filler.json        AnimeFillerList snapshot for ~50 anime.
 - res/font/*.ttf          Inter + Sora + Noto Sans Devanagari (OFL).
 - assets/lottie/*.json    authored Lottie animations (empty states).
 - res/drawable-nodpi/splash_collage.webp  poster-collage splash.
Snapshot date stamped in seed.json; refresh = re-run this script.
Token is read from Tmdb.kt (embedded read token), never printed.
"""
import io, json, math, os, random, re, sys, urllib.request, urllib.error
from concurrent.futures import ThreadPoolExecutor
from datetime import date
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "app/src/main/assets"
SEED = ASSETS / "seed"
FONTDIR = ROOT / "app/src/main/res/font"
SNAPSHOT = date.today().isoformat()
UA = {"User-Agent": "TrackIt-asset-builder/1.0"}

tmdb_kt = (ROOT / "app/src/main/java/io/github/monkeyddavid09/trackit/data/Tmdb.kt").read_text()
TOKEN = re.search(r"eyJ[A-Za-z0-9_.-]+", tmdb_kt).group(0)

def get(url, headers=None, timeout=30):
    req = urllib.request.Request(url, headers={**UA, **(headers or {})})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        return r.read()

def tmdb(path):
    return json.loads(get("https://api.themoviedb.org/3" + path,
                          {"Authorization": f"Bearer {TOKEN}"}))

GENRES = {}
for kind in ("movie", "tv"):
    for g in tmdb(f"/genre/{kind}/list")["genres"]:
        GENRES[g["id"]] = g["name"]

def norm(item, kind):
    title = item.get("title") or item.get("name") or ""
    orig = item.get("original_title") or item.get("original_name") or ""
    rel = item.get("release_date") or item.get("first_air_date") or ""
    return {
        "tmdb": item["id"], "type": "movie" if kind == "movie" else "show",
        "title": title, "orig": orig if orig != title else "",
        "year": int(rel[:4]) if rel[:4].isdigit() else None,
        "rating": round(item.get("vote_average") or 0, 1),
        "votes": item.get("vote_count") or 0,
        "pop": round(item.get("popularity") or 0, 1),
        "genres": [GENRES[g] for g in item.get("genre_ids", []) if g in GENRES][:3],
        "overview": (item.get("overview") or "")[:280],
        "posterPath": item.get("poster_path") or "",
        "backdropPath": item.get("backdrop_path") or "",
        "lang": item.get("original_language") or "",
    }

def rail(path, kind, pages=2, take=30):
    out, seen = [], set()
    for p in range(1, pages + 1):
        sep = "&" if "?" in path else "?"
        try:
            data = tmdb(f"{path}{sep}page={p}")
        except Exception as e:
            print("rail fail", path, e); break
        for it in data.get("results", []):
            n = norm(it, kind)
            if n["tmdb"] in seen or not n["posterPath"]:
                continue
            seen.add(n["tmdb"]); out.append(n)
    return out[:take]

print("fetching rails...")
RAILS = {
    "trendingMovies": rail("/trending/movie/week", "movie"),
    "trendingShows": rail("/trending/tv/week", "tv"),
    "popularMovies": rail("/movie/popular", "movie"),
    "popularShows": rail("/tv/popular", "tv"),
    "topMovies": rail("/movie/top_rated", "movie"),
    "topShows": rail("/tv/top_rated", "tv"),
    "nowPlaying": rail("/movie/now_playing?region=IN", "movie"),
    "upcoming": rail("/movie/upcoming?region=IN", "movie"),
    "indianMovies": rail("/discover/movie?sort_by=popularity.desc&with_original_language=hi|te|ta|ml|kn|bn|mr|pa", "movie", pages=3, take=36),
    "indianShows": rail("/discover/tv?sort_by=popularity.desc&with_original_language=hi|te|ta|ml|kn|bn|mr|pa", "tv", pages=2, take=30),
    "anime": rail("/discover/tv?sort_by=popularity.desc&with_genres=16&with_original_language=ja", "tv", pages=3, take=36),
    "animeMovies": rail("/discover/movie?sort_by=popularity.desc&with_genres=16&with_original_language=ja", "movie", pages=2, take=30),
}
for k, v in RAILS.items():
    print(k, len(v))

# Unique seed titles (poster pack), rail order preserved.
unique, seen = [], set()
for items in RAILS.values():
    for n in items:
        key = (n["type"], n["tmdb"])
        if key not in seen:
            seen.add(key); unique.append(n)
print("unique seed titles", len(unique))

from PIL import Image
(SEED / "posters").mkdir(parents=True, exist_ok=True)
(SEED / "backdrops").mkdir(parents=True, exist_ok=True)

def dominant_and_tiny(img_bytes):
    im = Image.open(io.BytesIO(img_bytes)).convert("RGB")
    small = im.resize((8, 12))
    px = list(small.getdata())
    avg = tuple(sum(c[i] for c in px) // len(px) for i in range(3))
    buf = io.BytesIO(); small.save(buf, "JPEG", quality=55)
    import base64
    return "#%02x%02x%02x" % avg, base64.b64encode(buf.getvalue()).decode()

def fetch_poster(n):
    name = f"{n['type']}_{n['tmdb']}.jpg"
    dest = SEED / "posters" / name
    try:
        raw = get("https://image.tmdb.org/t/p/w342" + n["posterPath"])
        im = Image.open(io.BytesIO(raw)).convert("RGB")
        buf = io.BytesIO(); im.save(buf, "JPEG", quality=76, optimize=True)
        data = buf.getvalue(); dest.write_bytes(data)
        color, tiny = dominant_and_tiny(data)
        n["poster"] = f"seed/posters/{name}"
        n["color"] = color; n["tiny"] = tiny
        return len(data)
    except Exception as e:
        print("poster fail", n["title"], e); n["poster"] = ""; return 0

# Poster pack cap: first 280 unique titles (rail-priority order) ship
# local posters; the rest keep a remote TMDB poster URL in seed.json.
for n in unique[280:]:
    n["poster"] = "https://image.tmdb.org/t/p/w342" + n["posterPath"]
    n["color"] = ""; n["tiny"] = ""
with ThreadPoolExecutor(max_workers=12) as pool:
    total = sum(pool.map(fetch_poster, unique[:280]))
print("posters bytes", total)

# Backdrops for top trending (detail fanart placeholder / hero seed).
backdrop_titles = (RAILS["trendingMovies"][:10] + RAILS["trendingShows"][:10])
def fetch_backdrop(n):
    if not n["backdropPath"]:
        return 0
    name = f"{n['type']}_{n['tmdb']}.jpg"
    try:
        raw = get("https://image.tmdb.org/t/p/w780" + n["backdropPath"])
        im = Image.open(io.BytesIO(raw)).convert("RGB")
        buf = io.BytesIO(); im.save(buf, "JPEG", quality=78, optimize=True)
        data = buf.getvalue(); (SEED / "backdrops" / name).write_bytes(data)
        n["backdrop"] = f"seed/backdrops/{name}"
        return len(data)
    except Exception:
        return 0
with ThreadPoolExecutor(max_workers=10) as pool:
    print("backdrops bytes", sum(pool.map(fetch_backdrop, backdrop_titles)))

# Propagate poster/backdrop/colour to every rail copy of a title
# (each rail holds its own dict from norm()).
by_key = {(n["type"], n["tmdb"]): n for n in unique}
for items in RAILS.values():
    for n in items:
        src = by_key.get((n["type"], n["tmdb"]))
        if src is not None and src is not n:
            for f in ("poster", "color", "tiny", "backdrop"):
                if src.get(f):
                    n[f] = src[f]

seed_doc = {
    "version": 1, "snapshot": SNAPSHOT,
    "source": "TMDB (trending/popular/top-rated/Indian/anime rails)",
    "rails": {k: [{kk: vv for kk, vv in n.items()
                    if kk not in ("posterPath", "backdropPath")} for n in v]
              for k, v in RAILS.items()},
}
(SEED / "seed.json").write_text(json.dumps(seed_doc, ensure_ascii=False, separators=(",", ":")))
print("seed.json", (SEED / "seed.json").stat().st_size)

# ---- Offline search index: popularity-ordered discover sweep ----
print("search index sweep...")
index, iseen = [], set()
def sweep(kind, pages):
    rows = []
    def one(p):
        try:
            return tmdb(f"/discover/{kind}?sort_by=popularity.desc&page={p}").get("results", [])
        except Exception:
            return []
    with ThreadPoolExecutor(max_workers=10) as pool:
        for results in pool.map(one, range(1, pages + 1)):
            for it in results:
                n = norm(it, kind)
                rows.append([n["tmdb"], 0 if kind == "movie" else 1, n["title"],
                             n["orig"], n["year"] or 0, n["rating"], n["pop"],
                             ",".join(n["genres"]), n["posterPath"]])
    return rows
for row in sweep("movie", 150) + sweep("tv", 100):
    key = (row[1], row[0])
    if key in iseen or not row[2]:
        continue
    iseen.add(key); index.append(row)
# Seed titles guaranteed present.
for n in unique:
    key = (0 if n["type"] == "movie" else 1, n["tmdb"])
    if key not in iseen:
        iseen.add(key)
        index.append([n["tmdb"], key[0], n["title"], n["orig"], n["year"] or 0,
                      n["rating"], n["pop"], ",".join(n["genres"]), n["posterPath"]])
index.sort(key=lambda r: -r[6])
idx_doc = {"version": 1, "snapshot": SNAPSHOT, "count": len(index), "rows": index}
(SEED / "search_index.json").write_text(json.dumps(idx_doc, ensure_ascii=False, separators=(",", ":")))
print("search_index", len(index), (SEED / "search_index.json").stat().st_size)

# ---- Box-office snapshot for seed movies (TMDB budget/revenue) ----
print("box office snapshot...")
movies = [n for n in unique if n["type"] == "movie"]
def bo(n):
    try:
        d = tmdb(f"/movie/{n['tmdb']}")
        if (d.get("budget") or 0) > 0 or (d.get("revenue") or 0) > 0:
            return str(n["tmdb"]), {
                "title": n["title"], "year": n["year"],
                "budget": d.get("budget") or 0, "revenue": d.get("revenue") or 0,
                "runtime": d.get("runtime") or 0,
                "imdb": d.get("imdb_id") or "",
            }
    except Exception:
        pass
    return None
with ThreadPoolExecutor(max_workers=10) as pool:
    bo_rows = dict(r for r in pool.map(bo, movies) if r)
bo_doc = {"version": 1, "snapshot": SNAPSHOT, "source": "TMDB", "movies": bo_rows}
(SEED / "boxoffice.json").write_text(json.dumps(bo_doc, ensure_ascii=False, separators=(",", ":")))
print("boxoffice", len(bo_rows), (SEED / "boxoffice.json").stat().st_size)

# ---- Anime filler expansion (AnimeFillerList) ----
print("filler expansion...")
SLUGS = ["naruto", "naruto-shippuden", "one-piece", "black-clover", "bleach",
         "boruto-naruto-next-generations", "attack-titan", "demon-slayer",
         "jujutsu-kaisen", "my-hero-academia", "dragon-ball", "dragon-ball-z",
         "dragon-ball-super", "dragon-ball-gt", "fairy-tail", "hunter-x-hunter",
         "fullmetal-alchemist", "fullmetal-alchemist-brotherhood", "inuyasha",
         "gintama", "detective-conan", "pokemon", "yu-gi-oh", "digimon-adventure",
         "sailor-moon", "one-punch-man", "mob-psycho-100", "chainsaw-man",
         "spy-x-family", "frieren-beyond-journeys-end", "solo-leveling",
         "re-zero", "sword-art-online", "tokyo-ghoul", "death-note",
         "code-geass", "steins-gate", "cowboy-bebop", "neon-genesis-evangelion",
         "vinland-saga", "berserk", "jojos-bizarre-adventure", "haikyu",
         "kuroko-no-basket", "slam-dunk", "rurouni-kenshin", "yu-yu-hakusho",
         "ranma-12", "ranma-1-2", "doraemon", "shin-chan", "world-trigger",
         "the-seven-deadly-sins", "fire-force", "dr-stone", "made-in-abyss",
         "mushoku-tensei", "overlord", "that-time-i-got-reincarnated-as-a-slime"]
def ranges_of(eps):
    eps = sorted(eps); out = []
    if not eps: return ""
    start = prev = eps[0]
    for e in eps[1:]:
        if e == prev + 1: prev = e; continue
        out.append(f"{start}-{prev}" if prev > start else str(start))
        start = prev = e
    out.append(f"{start}-{prev}" if prev > start else str(start))
    return ",".join(out)

def parse_afl(html):
    text = re.sub(r"(?is)<script.*?</script>|<style.*?</style>", " ", html)
    text = re.sub(r"(?s)<[^>]+>", " ", text).replace("&nbsp;", " ").replace("&amp;", "&")
    text = re.sub(r"\s+", " ", text)
    sections = [("mixed", ["Mixed Canon/Filler Episodes", "Mixed Episodes"]),
                ("canon", ["Manga Canon Episodes", "Anime Canon Episodes", "Canon Episodes"]),
                ("filler", ["Filler Episodes"]), ("recap", ["Recap Episodes"])]
    out = {}
    for typ, labels in sections:
        for label in labels:
            m = re.search(r"(?<![\w/])" + re.escape(label) + r"\s*:", text, re.I)
            if not m: continue
            rest = text[m.start() + len(label):].lstrip(":")
            chunk_m = re.match(r"\s*:?\s*([0-9][0-9,\s\-–]*)", rest)
            chunk = chunk_m.group(1) if chunk_m else ""
            eps = set()
            for a, b, single in re.findall(r"(\d+)\s*[-–]\s*(\d+)|(\d+)", chunk):
                if single: eps.add(int(single))
                elif a and b and int(b) >= int(a): eps.update(range(int(a), int(b) + 1))
            for ep in eps:
                cur = out.get(ep)
                if cur is None or cur == "canon" or typ in ("filler", "recap"):
                    out[ep] = typ
            if typ != "canon": break
    if not out or 1 not in out:
        return None
    grouped = {}
    for ep, typ in out.items():
        grouped.setdefault(typ, set()).add(ep)
    return {t: ranges_of(e) for t, e in grouped.items() if e}

def fetch_filler(slug):
    try:
        html = get(f"https://www.animefillerlist.com/shows/{slug}", timeout=20).decode("utf-8", "ignore")
        parsed = parse_afl(html)
        return slug, parsed
    except Exception as e:
        print("filler fail", slug, e); return slug, None
with ThreadPoolExecutor(max_workers=8) as pool:
    filler = {s: p for s, p in pool.map(fetch_filler, SLUGS) if p}
filler_doc = {"version": 1, "snapshot": SNAPSHOT,
              "source": "AnimeFillerList", "shows": filler}
(SEED / "filler.json").write_text(json.dumps(filler_doc, ensure_ascii=False, separators=(",", ":")))
print("filler shows", len(filler), sorted(filler.keys()))
print("filler.json", (SEED / "filler.json").stat().st_size)

# ---- Fonts (OFL via Google Fonts) ----
print("fonts...")
FONTDIR.mkdir(parents=True, exist_ok=True)
FONTS = [("Inter", [400, 500, 600, 700, 800], "inter"),
         ("Sora", [600, 700, 800], "sora"),
         ("Noto Sans Devanagari", [400, 600, 700], "noto_devanagari")]
for family, weights, prefix in FONTS:
    q = family.replace(" ", "+")
    css = get(f"https://fonts.googleapis.com/css2?family={q}:wght@"
              + ";".join(map(str, weights)) + "&display=swap",
              {"User-Agent": "Mozilla/5.0"}).decode()
    # css2 with old UA returns ttf blocks per weight in order.
    blocks = re.findall(r"font-weight:\s*(\d+);[^}]*?url\((https://[^)]+\.ttf)\)", css, re.S)
    got = {}
    for w, url in blocks:
        got.setdefault(int(w), url)
    for w in weights:
        url = got.get(w)
        if not url:
            print("font missing", family, w); continue
        data = get(url)
        dest = FONTDIR / f"{prefix}_{w}.ttf"
        dest.write_bytes(data)
        print(dest.name, len(data))
    # OFL licence alongside (kept in repo, shrinkResources drops unused?
    # res/raw licence is referenced from Support credits count check).
(ROOT / "app/src/main/assets/licenses").mkdir(parents=True, exist_ok=True)
for fam, slug in [("Inter", "inter"), ("Sora", "sora"),
                  ("Noto Sans Devanagari", "notosansdevanagari")]:
    try:
        lic = get(f"https://raw.githubusercontent.com/google/fonts/main/ofl/{slug}/OFL.txt")
        (ROOT / f"app/src/main/assets/licenses/{slug}_OFL.txt").write_bytes(lic)
    except Exception as e:
        print("licence fail", fam, e)

# ---- Lottie animations (authored, real Lottie JSON) ----
print("lottie...")
LOT = ASSETS / "lottie"; LOT.mkdir(parents=True, exist_ok=True)
random.seed(21)
def kf(t, v, ease=True):
    d = {"t": t, "s": v}
    if ease:
        d["i"] = {"x": [0.42], "y": [1]}; d["o"] = {"x": [0.58], "y": [0]}
    return d
def layer(ind, shapes, pos_kf, scale_kf=None, rot_kf=None, op=100):
    ks = {"o": {"a": 0, "k": op},
          "r": {"a": 1, "k": rot_kf} if rot_kf else {"a": 0, "k": 0},
          "p": {"a": 1, "k": pos_kf},
          "a": {"a": 0, "k": [0, 0, 0]},
          "s": {"a": 1, "k": scale_kf} if scale_kf else {"a": 0, "k": [100, 100, 100]}}
    return {"ddd": 0, "ind": ind, "ty": 4, "nm": f"l{ind}", "sr": 1,
            "ks": ks, "ao": 0, "shapes": shapes, "ip": 0, "op": 120, "st": 0, "bm": 0}
def ellipse(w, h, color):
    return {"ty": "gr", "nm": "g", "it": [
        {"ty": "el", "p": {"a": 0, "k": [0, 0]}, "s": {"a": 0, "k": [w, h]}},
        {"ty": "fl", "c": {"a": 0, "k": color}, "o": {"a": 0, "k": 100}},
        {"ty": "tr", "p": {"a": 0, "k": [0, 0]}, "a": {"a": 0, "k": [0, 0]},
         "s": {"a": 0, "k": [100, 100]}, "r": {"a": 0, "k": 0}, "o": {"a": 0, "k": 100}}]}
def rect(w, h, r, color):
    return {"ty": "gr", "nm": "g", "it": [
        {"ty": "rc", "p": {"a": 0, "k": [0, 0]}, "s": {"a": 0, "k": [w, h]}, "r": {"a": 0, "k": r}},
        {"ty": "fl", "c": {"a": 0, "k": color}, "o": {"a": 0, "k": 100}},
        {"ty": "tr", "p": {"a": 0, "k": [0, 0]}, "a": {"a": 0, "k": [0, 0]},
         "s": {"a": 0, "k": [100, 100]}, "r": {"a": 0, "k": 0}, "o": {"a": 0, "k": 100}}]}
def star(points, outer, inner, color):
    return {"ty": "gr", "nm": "g", "it": [
        {"ty": "sr", "sy": 1, "pt": {"a": 0, "k": points},
         "p": {"a": 0, "k": [0, 0]}, "r": {"a": 0, "k": 0},
         "or": {"a": 0, "k": outer}, "os": {"a": 0, "k": 0},
         "ir": {"a": 0, "k": inner}, "is": {"a": 0, "k": 0}},
        {"ty": "fl", "c": {"a": 0, "k": color}, "o": {"a": 0, "k": 100}},
        {"ty": "tr", "p": {"a": 0, "k": [0, 0]}, "a": {"a": 0, "k": [0, 0]},
         "s": {"a": 0, "k": [100, 100]}, "r": {"a": 0, "k": 0}, "o": {"a": 0, "k": 100}}]}
ACCENT = [0.66, 0.78, 0.98, 1]; GOLD = [1, 0.72, 0.3, 1]
PINK = [0.91, 0.24, 0.51, 1]; GREEN = [0.13, 0.77, 0.37, 1]
MUTED = [0.6, 0.64, 0.7, 1]
def doc(name, layers, frames=120):
    return {"v": "5.7.4", "fr": 60, "ip": 0, "op": frames, "w": 400, "h": 400,
            "nm": name, "ddd": 0, "assets": [], "layers": layers}

# empty_search: radar rings + orbiting stars + magnifier dot
layers = []
for i, r in enumerate((70, 120, 170)):
    layers.append(layer(i + 1, [ellipse(r * 2, r * 2, [0.15, 0.2, 0.32, 1])],
                        [kf(0, [200, 200, 0])],
                        [kf(0, [60, 60, 100]), kf(60, [100, 100, 100]), kf(120, [60, 60, 100])],
                        op=35))
for i in range(36):
    ang = i / 36 * 2 * math.pi; rad = 60 + (i % 5) * 28
    x, y = 200 + rad * math.cos(ang), 200 + rad * math.sin(ang)
    layers.append(layer(10 + i, [star(4, 7 + i % 4 * 2, 3, GOLD if i % 3 else ACCENT)],
                        [kf(0, [x, y, 0]), kf(60, [200 + (rad + 14) * math.cos(ang + .5),
                                                   200 + (rad + 14) * math.sin(ang + .5), 0]),
                         kf(120, [x, y, 0])],
                        [kf(0, [50, 50, 100]), kf(30 + i % 30, [130, 130, 100]), kf(120, [50, 50, 100])],
                        [kf(0, [0]), kf(120, [180])]))
layers.append(layer(99, [ellipse(56, 56, ACCENT)],
                    [kf(0, [170, 170, 0]), kf(60, [235, 225, 0]), kf(120, [170, 170, 0])]))
(LOT / "empty_search.json").write_text(json.dumps(doc("empty_search", layers)))

# empty_list: stacked cards fanning + sparkles
layers = []
for i, (c, rot) in enumerate([(MUTED, -14), (ACCENT, 0), (GOLD, 14)]):
    layers.append(layer(i + 1, [rect(150, 210, 18, c)],
                        [kf(0, [200, 230, 0]), kf(60, [200 + rot * 3, 195, 0]), kf(120, [200, 230, 0])],
                        None, [kf(0, [0]), kf(60, [rot]), kf(120, [0])], op=90))
for i in range(28):
    x, y = random.uniform(40, 360), random.uniform(30, 180)
    layers.append(layer(10 + i, [star(4, random.uniform(5, 13), 2.5, GOLD if i % 2 else PINK)],
                        [kf(0, [x, y + 30, 0]), kf(60, [x, y, 0]), kf(120, [x, y + 30, 0])],
                        [kf(0, [20, 20, 100]), kf(40 + i % 40, [120, 120, 100]), kf(120, [20, 20, 100])],
                        [kf(0, [0]), kf(120, [90])]))
(LOT / "empty_list.json").write_text(json.dumps(doc("empty_list", layers)))

# loading_orbit: planet + orbiting moons + starfield (detail/loading)
layers = [layer(1, [ellipse(120, 120, ACCENT)],
                [kf(0, [200, 200, 0])],
                [kf(0, [90, 90, 100]), kf(60, [110, 110, 100]), kf(120, [90, 90, 100])])]
for i in range(90):
    x, y = random.uniform(10, 390), random.uniform(10, 390)
    layers.append(layer(10 + i, [ellipse(random.uniform(3, 8), random.uniform(3, 8),
                                         GOLD if i % 4 else [1, 1, 1, 1])],
                        [kf(0, [x, y, 0])],
                        [kf(0, [40, 40, 100]), kf(20 + i % 60, [140, 140, 100]), kf(120, [40, 40, 100])],
                        op=80))
for i, (rad, size, c) in enumerate([(105, 26, GOLD), (140, 18, PINK), (172, 14, GREEN)]):
    pts = []
    for f in range(0, 121, 10):
        a = f / 120 * 2 * math.pi + i * 2.1
        pts.append(kf(f, [200 + rad * math.cos(a), 200 + rad * 0.42 * math.sin(a), 0]))
    layers.append(layer(200 + i, [ellipse(size, size, c)], pts))
(LOT / "loading_orbit.json").write_text(json.dumps(doc("loading_orbit", layers)))

# success_confetti: check disc + confetti burst
layers = [layer(1, [ellipse(150, 150, GREEN)], [kf(0, [200, 210, 0])],
                [kf(0, [0, 0, 100]), kf(24, [115, 115, 100]), kf(40, [100, 100, 100]), kf(120, [100, 100, 100])]),
          layer(2, [rect(90, 20, 10, [1, 1, 1, 1])], [kf(0, [215, 200, 0])],
                [kf(0, [0, 0, 100]), kf(36, [100, 100, 100]), kf(120, [100, 100, 100])],
                [kf(0, [-45]), kf(120, [-45])]),
          layer(3, [rect(52, 20, 10, [1, 1, 1, 1])], [kf(0, [172, 222, 0])],
                [kf(0, [0, 0, 100]), kf(30, [100, 100, 100]), kf(120, [100, 100, 100])],
                [kf(0, [45]), kf(120, [45])])]
colors = [GOLD, PINK, ACCENT, GREEN, [0.65, 0.4, 1, 1]]
for i in range(140):
    ang = random.uniform(0, 2 * math.pi); dist = random.uniform(90, 190)
    x2, y2 = 200 + dist * math.cos(ang), 210 + dist * math.sin(ang) + 60
    layers.append(layer(10 + i, [rect(random.uniform(7, 14), random.uniform(4, 8), 2,
                                      colors[i % len(colors)])],
                        [kf(0, [200, 210, 0]), kf(50, [x2, y2 - 50, 0]), kf(120, [x2, y2 + 90, 0])],
                        [kf(0, [0, 0, 100]), kf(20, [100, 100, 100]), kf(120, [60, 60, 100])],
                        [kf(0, [0]), kf(120, [random.uniform(-540, 540)])]))
(LOT / "success_confetti.json").write_text(json.dumps(doc("success_confetti", layers)))
for f in sorted(LOT.glob("*.json")):
    print(f.name, f.stat().st_size)

# ---- Splash collage from seed posters ----
print("splash...")
poster_files = sorted((SEED / "posters").glob("*.jpg"))[:48]
W, H, cols = 1440, 2560, 4
cw, ch = W // cols, int(W // cols * 1.5)
canvas = Image.new("RGB", (W, H), (0, 0, 0))
for i, pf in enumerate(poster_files):
    try:
        im = Image.open(pf).convert("RGB").resize((cw, ch))
    except Exception:
        continue
    canvas.paste(im, ((i % cols) * cw, (i // cols) * ch))
dark = Image.new("RGB", (W, H), (0, 0, 10))
canvas = Image.blend(canvas, dark, 0.62)
# vertical gradient to black at bottom
grad = Image.new("L", (1, H))
for y in range(H):
    grad.putpixel((0, y), int(255 * max(0.0, (y / H - 0.45)) / 0.55))
canvas = Image.composite(Image.new("RGB", (W, H), (0, 0, 0)), canvas,
                         grad.resize((W, H)))
out = ROOT / "app/src/main/res/drawable-nodpi/splash_collage.webp"
out.parent.mkdir(parents=True, exist_ok=True)
canvas.save(out, "WEBP", quality=82)
print("splash", out.stat().st_size)

print("DONE snapshot", SNAPSHOT)
