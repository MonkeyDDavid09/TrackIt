#!/usr/bin/env python3
"""Download Gradle dependencies into a local file Maven repo using curl-equivalent
(python urllib honours the proxy env). Java/Gradle cannot reach the network in this VM
(direct TCP blocked), so Gradle builds offline against this repo.

Resolver: follows Gradle .module metadata when present, else POMs (with parent POM
dependencyManagement/properties). Extra artifacts are harmless; missing ones are not.
"""
import json, os, re, sys, urllib.request, urllib.error
import xml.etree.ElementTree as ET
from pathlib import Path

LOCAL = Path.home() / "workspace/toolchains/maven-local"
REPOS = [
    "https://dl.google.com/dl/android/maven2",
    "https://repo1.maven.org/maven2",
    "https://plugins.gradle.org/m2",
]
NS = {"m": "http://maven.apache.org/POM/4.0.0"}

# (group, artifact, version) roots: plugins + app deps + test deps
ROOTS = [
    ("com.airbnb.android", "lottie-compose", "6.7.1"),  # alpha21
    ("io.coil-kt", "coil-compose", "2.7.0"),
    ("io.coil-kt", "coil", "2.7.0"),
    ("com.squareup.okhttp3", "okhttp", "4.12.0"),
    ("androidx.work", "work-runtime-ktx", "2.12.0"),
    ("androidx.room", "room-runtime", "2.8.5"),
    ("androidx.room", "room-ktx", "2.8.5"),
    ("androidx.room", "room-compiler", "2.8.5"),
    ("com.google.code.gson", "gson", "2.15.0"),
    ("androidx.documentfile", "documentfile", "1.1.0"),
    ("com.android.application", "com.android.application.gradle.plugin", "9.5.3"),
    ("org.jetbrains.kotlin.android", "org.jetbrains.kotlin.android.gradle.plugin", "2.3.21"),
    ("org.jetbrains.kotlin.plugin.compose", "org.jetbrains.kotlin.plugin.compose.gradle.plugin", "2.3.21"),
    ("com.google.devtools.ksp", "com.google.devtools.ksp.gradle.plugin", "2.3.16"),
    ("androidx.compose", "compose-bom", "2026.12.00"),
    ("androidx.core", "core-ktx", "1.20.0"),
    ("androidx.activity", "activity-compose", "1.13.1"),
    ("androidx.lifecycle", "lifecycle-runtime-compose", "2.11.1"),
    ("androidx.lifecycle", "lifecycle-viewmodel-compose", "2.11.1"),
    ("androidx.room", "room-runtime", "2.8.5"),
    ("androidx.room", "room-ktx", "2.8.5"),
    ("androidx.room", "room-compiler", "2.8.5"),
    ("androidx.work", "work-runtime-ktx", "2.12.0"),
    ("androidx.health.connect", "connect-client", "1.1.0"),
    ("com.google.android.gms", "play-services-auth", "22.0.0"),
    ("com.google.code.gson", "gson", "2.15.0"),
    ("androidx.documentfile", "documentfile", "1.1.0"),
    ("com.google.devtools.ksp", "symbol-processing-gradle-plugin", "2.3.16"),
    ("com.google.devtools.ksp", "symbol-processing", "2.3.16"),
    ("com.google.devtools.ksp", "symbol-processing-api", "2.3.16"),
    ("androidx.compose.ui", "ui-test-manifest", "1.13.1"),
    ("androidx.lifecycle", "lifecycle-livedata", "2.11.1"),
    ("androidx.lifecycle", "lifecycle-service", "2.11.1"),
    ("org.jetbrains.kotlinx", "kotlinx-coroutines-guava", "1.9.0"),
    ("org.jetbrains.kotlinx", "kotlinx-coroutines-play-services", "1.9.0"),
    ("androidx.compose.ui", "ui-test-manifest", "1.13.1."),
    ("androidx.lifecycle", "lifecycle-livedata", "2.11.1."),
    ("androidx.lifecycle", "lifecycle-service", "2.11.1."),
    ("org.jetbrains.kotlinx", "kotlinx-coroutines-guava", "1.9.0."),
    ("org.jetbrains.kotlinx", "kotlinx-coroutines-play-services", "1.9.0."),
    ("com.google.devtools.ksp", "symbol-processing-aa-embeddable", "2.3.16"),
    ("androidx.compose.ui", "ui-test-junit4", "1.13.1"),
    ("androidx.compose.ui", "ui-test", "1.13.1"),
    ("com.almworks.sqlite4java", "sqlite4java", "1.0.392"),
    ("org.sonatype.oss", "oss-parent", "4"),
    ("org.robolectric", "sandbox", "4.16.1"),
    ("org.robolectric", "shadows-framework", "4.16.1"),
    ("org.robolectric", "resources", "4.16.1"),
    ("org.robolectric", "utils", "4.16.1"),
    ("org.robolectric", "annotations", "4.16.1"),
    ("org.robolectric", "junit", "4.16.1"),
    ("org.robolectric", "pluginapi", "4.16.1"),
    ("org.robolectric", "shadowapi", "4.16.1"),
    ("org.robolectric", "nativeruntime", "4.16.1"),
    ("org.robolectric", "nativeruntime-dist-compat", "4.16.1"),
    ("com.google.mlkit", "pose-detection", "18.0.0-beta5"),
    ("androidx.camera", "camera-camera2", "1.7.0"),
    ("androidx.camera", "camera-lifecycle", "1.7.0"),
    ("androidx.camera", "camera-view", "1.7.0"),
    ("androidx.camera", "camera-core", "1.7.0"),
    ("androidx.emoji2", "emoji2-views-helper", "1.7.0"),
    ("androidx.tracing", "tracing-ktx", "1.3.0"),
    ("androidx.work", "work-multiprocess", "2.12.0"),
    ("junit", "junit", "4.13.2"),
    ("org.robolectric", "robolectric", "4.16.1"),
]
# Versionless Compose deps resolved from the BOM (filled in after BOM parse).
COMPOSE_ARTIFACTS = [
    ("androidx.compose.ui", "ui"),
    ("androidx.compose.ui", "ui-graphics"),
    ("androidx.compose.ui", "ui-tooling-preview"),
    ("androidx.compose.ui", "ui-test-junit4"),
    ("androidx.compose.ui", "ui-test-manifest"),
    ("androidx.compose.foundation", "foundation"),
    ("androidx.compose.animation", "animation"),
    ("androidx.compose.material3", "material3"),
    ("androidx.compose.material", "material-icons-extended"),
]

seen = set()
queue = []
bom_versions = {}


def path_for(group, artifact, version, filename):
    return LOCAL / group.replace(".", "/") / artifact / version / filename


def fetch(url):
    req = urllib.request.Request(url, headers={"User-Agent": "ChopperPlayer-build/1.0"})
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return r.read()
    except Exception:
        return None


def download(group, artifact, version, filename):
    """Try each repo; save into local layout. Returns bytes or None."""
    dest = path_for(group, artifact, version, filename)
    if dest.exists() and dest.stat().st_size > 0:
        return dest.read_bytes()
    rel = f"{group.replace('.', '/')}/{artifact}/{version}/{filename}"
    for repo in REPOS:
        data = fetch(f"{repo}/{rel}")
        if data:
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_bytes(data)
            return data
    return None


def subst(value, props):
    if value is None:
        return None
    for _ in range(5):
        m = re.search(r"\$\{([^}]+)\}", value)
        if not m:
            break
        value = value.replace(m.group(0), props.get(m.group(1), m.group(0)))
    return value


def parse_pom(data, group, artifact, version, depth=0):
    """Return (dependencies, managed_versions, packaging)."""
    if data is None or depth > 6:
        return [], {}, "jar"
    try:
        root = ET.fromstring(data)
    except ET.ParseError:
        return [], {}, "jar"

    def text(el, tag):
        child = el.find(f"m:{tag}", NS)
        return child.text.strip() if child is not None and child.text else None

    props = {}
    props_el = root.find("m:properties", NS)
    if props_el is not None:
        for child in props_el:
            tag = child.tag.split("}")[-1]
            if child.text:
                props[tag] = child.text.strip()
    props.setdefault("project.version", version)
    props.setdefault("project.groupId", group)
    props.setdefault("pom.version", version)

    managed = {}
    parent = root.find("m:parent", NS)
    if parent is not None:
        pg, pa, pv = text(parent, "groupId"), text(parent, "artifactId"), text(parent, "version")
        if pg and pa and pv:
            pv = subst(pv, props)
            parent_data = download(pg, pa, pv, f"{pa}-{pv}.pom")
            _, parent_managed, _ = parse_pom(parent_data, pg, pa, pv, depth + 1)
            managed.update(parent_managed)

    dm = root.find("m:dependencyManagement/m:dependencies", NS)
    if dm is not None:
        for dep in dm.findall("m:dependency", NS):
            dg, da, dv = text(dep, "groupId"), text(dep, "artifactId"), text(dep, "version")
            scope = text(dep, "scope")
            dtype = text(dep, "type")
            if dg and da and dv:
                dv = subst(dv, props)
                if scope == "import" and dtype == "pom":
                    bom_data = download(dg, da, dv, f"{da}-{dv}.pom")
                    _, bom_managed, _ = parse_pom(bom_data, dg, da, dv, depth + 1)
                    managed.update(bom_managed)
                else:
                    managed[(dg, da)] = dv

    deps = []
    deps_el = root.find("m:dependencies", NS)
    if deps_el is not None:
        for dep in deps_el.findall("m:dependency", NS):
            dg, da, dv = text(dep, "groupId"), text(dep, "artifactId"), text(dep, "version")
            scope = text(dep, "scope") or "compile"
            optional = text(dep, "optional") == "true"
            dtype = text(dep, "type") or "jar"
            if not dg or not da or optional:
                continue
            if scope in ("test", "provided", "system"):
                continue
            dg, da = subst(dg, props), subst(da, props)
            dv = subst(dv, props) if dv else managed.get((dg, da))
            if dv and not dv.startswith("$") and "[" not in dv:
                deps.append((dg, da, dv))
    packaging = text(root, "packaging") or "jar"
    return deps, managed, packaging


def process(group, artifact, version):
    key = (group, artifact, version)
    # seen is managed by caller in parallel mode; keep for serial safety
    seen.add(key)
    base = f"{artifact}-{version}"
    pom_data = download(group, artifact, version, f"{base}.pom")
    module_data = download(group, artifact, version, f"{base}.module")
    deps = []
    packaging = "jar"
    if pom_data:
        pom_deps, managed, packaging = parse_pom(pom_data, group, artifact, version)
        deps += pom_deps
        if artifact == "compose-bom":
            bom_versions.update(managed)
    files = []
    if module_data:
        try:
            module = json.loads(module_data)
            for variant in module.get("variants", []):
                name = variant.get("name", "")
                if "sources" in name or "javadoc" in name:
                    continue
                for dep in variant.get("dependencies", []):
                    dg, da = dep.get("group"), dep.get("module")
                    dv = (dep.get("version") or {}).get("requires") or \
                         (dep.get("version") or {}).get("prefers")
                    if dg and da and dv:
                        deps.append((dg, da, dv))
                for f in variant.get("files", []):
                    files.append(f.get("url") or f.get("name"))
        except json.JSONDecodeError:
            pass
    # Main artifact file(s)
    exts = []
    if packaging in ("aar", "jar", "bundle"):
        exts.append("jar" if packaging == "bundle" else packaging)
    if files:
        for f in files:
            if f and not f.endswith(("-sources.jar", "-javadoc.jar")):
                download(group, artifact, version, f)
    elif packaging not in ("pom",):
        got = None
        for ext in exts + (["aar", "jar"] if packaging == "jar" else []):
            got = download(group, artifact, version, f"{base}.{ext}")
            if got:
                break
        if not got:
            print(f"  !! no artifact file for {group}:{artifact}:{version} packaging={packaging}")
    if pom_data is None and module_data is None:
        print(f"  !! NOT FOUND {group}:{artifact}:{version}")
    return deps


def main():
    LOCAL.mkdir(parents=True, exist_ok=True)
    queue.extend(ROOTS)
    for arg in sys.argv[1:]:
        parts = arg.split(":")
        if len(parts) == 3:
            queue.append(tuple(parts))
    # BOM first so Compose versions are known
    process(*ROOTS[3])
    for group, artifact in COMPOSE_ARTIFACTS:
        version = bom_versions.get((group, artifact))
        if version:
            queue.append((group, artifact, version))
            print(f"BOM {group}:{artifact}:{version}")
        else:
            print(f"!! BOM has no version for {group}:{artifact}")
    # Parallel fetch: coordinates are independent, files land in the local repo.
    import threading
    from concurrent.futures import ThreadPoolExecutor
    lock = threading.Lock()
    pending = list(queue)
    queue.clear()

    def worker(coord):
        group, artifact, version = coord
        with lock:
            if coord in seen:
                return []
            seen.add(coord)
        print(f"{group}:{artifact}:{version}", flush=True)
        return process(group, artifact, version) or []

    with ThreadPoolExecutor(max_workers=10) as pool:
        futures = [pool.submit(worker, c) for c in pending]
        while futures:
            done_futures = [f for f in futures if f.done()]
            if not done_futures:
                import time; time.sleep(0.2); continue
            for f in done_futures:
                futures.remove(f)
                for dep in f.result() or []:
                    if dep not in seen:
                        futures.append(pool.submit(worker, dep))
    print(f"\nDone: {len(seen)} coordinates in {LOCAL}")


if __name__ == "__main__":
    main()
