#!/usr/bin/env python3
"""Escanea y actualiza app/src/main/assets/mirrors.txt usando solo stdlib de Python 3."""

from __future__ import annotations

import argparse
import concurrent.futures
import http.client
import socket
import ssl
import sys
import urllib.parse
from pathlib import Path
from typing import Optional

ROOT_DIR = Path(__file__).resolve().parent.parent
MIRRORS_PATH = ROOT_DIR / "app" / "src" / "main" / "assets" / "mirrors.txt"
BLOCKLIST_PATH = ROOT_DIR / "app" / "src" / "main" / "assets" / "ad_blocklist.txt"

PREFERRED_PRIMARY_URL = "https://futbolvivo.tv/"
USER_AGENT = (
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
)
CONNECT_TIMEOUT_S = 10
MAX_REDIRECTS = 3
MAX_WORKERS = 6
MAX_ATTEMPTS = 2
MIN_SURVIVING_MIRRORS = 3

ALIVE_ANTI_BOT_CODES = {403, 405, 429}
REDIRECT_CODES = {301, 302, 303, 307, 308}

AD_URL_SIGNATURES = (
    "sub3=invoke_layer",
    "invoke_layer",
    "/jump/next.php",
    "click?trvid=",
    "/q3yj0q0s",
    "&scrwidth=",
    "/aclib.js",
    "/script/suurl",
    "js_build=iclick",
    "/pixel/ase",
    "/ut/hb.php",
    "?uido=",
    "&uido=",
    "/invoke.js",
    "/sfp.js",
)

COMPOUND_SUFFIXES = {
    "com.es", "nom.es", "org.es", "gob.es", "edu.es",
    "co.uk", "org.uk", "ac.uk",
    "com.ar", "com.mx", "com.co", "com.pe", "com.br", "com.uy", "com.cl",
    "com.ec", "com.ve", "com.py", "com.bo",
    "com.au", "net.au", "org.au", "co.nz",
    "com.tr", "com.ua", "co.jp", "co.in", "com.cn", "com.tw", "com.hk", "com.sg",
}

HEADER_LINES = [
    "# Lista oficial de direcciones de Fútbol en Casa.",
    "# Una URL HTTPS por línea. La primera línea se usa como \"Principal\".",
    "# Las líneas vacías o que empiezan por '#' se ignoran.",
]


def load_blocklist(path: Path) -> set[str]:
    if not path.is_file():
        return set()
    domains: set[str] = set()
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip().lower().lstrip(".")
        if not line or line.startswith("#"):
            continue
        domains.add(line)
    return domains


def is_blocked_host(host: str, blocklist: set[str]) -> bool:
    current = host.lower().strip(".")
    while "." in current:
        if current in blocklist:
            return True
        current = current.split(".", 1)[1]
    return False


def is_known_ad_url(url: str) -> bool:
    lower = url.lower()
    return any(sig in lower for sig in AD_URL_SIGNATURES)


def normalize_url(raw: str) -> Optional[str]:
    trimmed = raw.strip()
    if not trimmed or any(ch.isspace() for ch in trimmed):
        return None
    if not trimmed.lower().startswith("https://"):
        return None
    parsed = urllib.parse.urlsplit(trimmed)
    if parsed.scheme.lower() != "https" or not parsed.hostname or parsed.username or parsed.password:
        return None
    host = parsed.hostname.lower().strip(".")
    if "." not in host or ".." in host:
        return None
    port_part = f":{parsed.port}" if parsed.port and parsed.port != 443 else ""
    path_part = parsed.path or "/"
    query_part = f"?{parsed.query}" if parsed.query else ""
    return f"https://{host}{port_part}{path_part}{query_part}"


def canonical_key(url: str) -> str:
    parsed = urllib.parse.urlsplit(url)
    host = (parsed.hostname or "").lower()
    port_part = f":{parsed.port}" if parsed.port and parsed.port != 443 else ""
    path_part = "" if parsed.path in ("", "/") else parsed.path
    query_part = f"?{parsed.query}" if parsed.query else ""
    return f"https://{host}{port_part}{path_part}{query_part}"


def root_url(url: str) -> Optional[str]:
    normalized = normalize_url(url)
    if not normalized:
        return None
    parsed = urllib.parse.urlsplit(normalized)
    host = (parsed.hostname or "").lower()
    port_part = f":{parsed.port}" if parsed.port and parsed.port != 443 else ""
    return f"https://{host}{port_part}/"


def site_root(url: str) -> Optional[str]:
    parsed = urllib.parse.urlsplit(url)
    host = (parsed.hostname or "").lower().strip(".")
    if not host or "." not in host:
        return None
    labels = host.split(".")
    if len(labels) == 4 and all(lbl.isdigit() for lbl in labels):
        return host
    last_two = f"{labels[-2]}.{labels[-1]}"
    if last_two in COMPOUND_SUFFIXES and len(labels) >= 3:
        return f"{labels[-3]}.{last_two}"
    return last_two


def load_mirrors(path: Path) -> list[str]:
    seen: set[str] = set()
    urls: list[str] = []
    for raw in path.read_text(encoding="utf-8").splitlines():
        trimmed = raw.strip()
        if not trimmed or trimmed.startswith("#"):
            continue
        normalized = normalize_url(trimmed)
        if not normalized:
            continue
        key = canonical_key(normalized)
        if key not in seen:
            seen.add(key)
            urls.append(normalized)
    return urls


def probe_once(initial_url: str, blocklist: set[str]) -> tuple[str, Optional[str]]:
    """Devuelve (estado, url_redirigida) donde estado es 'alive', 'redirected' o 'dead'."""
    current_url = initial_url
    hops = 0
    context = ssl.create_default_context()

    while True:
        parsed = urllib.parse.urlsplit(current_url)
        if parsed.scheme.lower() != "https" or not parsed.hostname:
            return ("dead", None)

        host = parsed.hostname
        port = parsed.port or 443
        path = parsed.path or "/"
        if parsed.query:
            path = f"{path}?{parsed.query}"

        conn: Optional[http.client.HTTPSConnection] = None
        try:
            conn = http.client.HTTPSConnection(
                host=host,
                port=port,
                timeout=CONNECT_TIMEOUT_S,
                context=context,
            )
            conn.request(
                "GET",
                path,
                headers={
                    "User-Agent": USER_AGENT,
                    "Accept": "text/html,application/xhtml+xml,*/*;q=0.8",
                    "Connection": "close",
                },
            )
            resp = conn.getresponse()
            status = resp.status
            location = resp.getheader("Location")
        except (socket.gaierror, ssl.SSLError, TimeoutError, OSError, http.client.HTTPException):
            return ("dead", None)
        finally:
            if conn is not None:
                try:
                    conn.close()
                except OSError:
                    pass

        if status in REDIRECT_CODES:
            if not location or hops >= MAX_REDIRECTS:
                return ("dead", None)
            next_url = urllib.parse.urljoin(current_url, location)
            normalized_next = normalize_url(next_url)
            if not normalized_next:
                return ("alive", None)
            next_host = (urllib.parse.urlsplit(normalized_next).hostname or "").lower()
            if is_blocked_host(next_host, blocklist) or is_known_ad_url(normalized_next):
                return ("alive", None)
            current_url = normalized_next
            hops += 1
            continue

        if 200 <= status <= 299 or status in ALIVE_ANTI_BOT_CODES:
            if site_root(initial_url) != site_root(current_url):
                return ("redirected", current_url)
            return ("alive", None)
        return ("dead", None)


def probe_mirror(url: str, blocklist: set[str]) -> tuple[str, str, Optional[str]]:
    last_status = "dead"
    last_redirect: Optional[str] = None
    for _ in range(MAX_ATTEMPTS):
        status, redirect_url = probe_once(url, blocklist)
        if status in ("alive", "redirected"):
            return (url, status, redirect_url)
        last_status = status
        last_redirect = redirect_url
    return (url, last_status, last_redirect)


def main() -> int:
    parser = argparse.ArgumentParser(description="Verifica y actualiza assets/mirrors.txt")
    parser.add_argument("--dry-run", action="store_true", help="No modifica el archivo mirrors.txt")
    args = parser.parse_args()

    if not MIRRORS_PATH.is_file():
        print(f"ERROR: no existe {MIRRORS_PATH}", file=sys.stderr)
        return 1

    original_urls = load_mirrors(MIRRORS_PATH)
    blocklist = load_blocklist(BLOCKLIST_PATH)
    print(f"Comprobando {len(original_urls)} direcciones (blocklist: {len(blocklist)} dominios)...")

    results: dict[str, tuple[str, Optional[str]]] = {}
    with concurrent.futures.ThreadPoolExecutor(max_workers=MAX_WORKERS) as executor:
        futures = [executor.submit(probe_mirror, url, blocklist) for url in original_urls]
        for future in concurrent.futures.as_completed(futures):
            url, status, redirect_url = future.result()
            results[url] = (status, redirect_url)
            extra = f" -> {redirect_url}" if redirect_url else ""
            print(f"  [{status.upper():10}] {url}{extra}")

    surviving: list[str] = []
    seen_keys: set[str] = set()
    existing_keys = {canonical_key(u) for u in original_urls}
    discovered: list[str] = []

    for url in original_urls:
        status, redirect_url = results.get(url, ("dead", None))
        if status in ("alive", "redirected"):
            key = canonical_key(url)
            if key not in seen_keys:
                seen_keys.add(key)
                surviving.append(url)
        if status == "redirected" and redirect_url:
            dest_root = root_url(redirect_url)
            if dest_root:
                dest_host = (urllib.parse.urlsplit(dest_root).hostname or "").lower()
                dest_key = canonical_key(dest_root)
                if (
                    dest_key not in seen_keys
                    and dest_key not in existing_keys
                    and not is_blocked_host(dest_host, blocklist)
                    and not is_known_ad_url(redirect_url)
                    and not is_known_ad_url(dest_root)
                ):
                    seen_keys.add(dest_key)
                    discovered.append(dest_root)

    final_urls = surviving + discovered

    # Mantener futbolvivo.tv como Principal siempre que siga viva.
    preferred_key = canonical_key(PREFERRED_PRIMARY_URL)
    preferred_idx = next(
        (i for i, u in enumerate(final_urls) if canonical_key(u) == preferred_key),
        None,
    )
    if preferred_idx is not None and preferred_idx != 0:
        final_urls.insert(0, final_urls.pop(preferred_idx))

    print(
        f"Resumen: vivas={len(surviving)}, nuevas={len(discovered)}, "
        f"eliminadas={len(original_urls) - len(surviving)}, total_final={len(final_urls)}"
    )

    if len(final_urls) < MIN_SURVIVING_MIRRORS:
        print(
            f"ABORTADO: solo sobrevivieron {len(final_urls)} direcciones "
            f"(mínimo requerido: {MIN_SURVIVING_MIRRORS}). No se modifica {MIRRORS_PATH}.",
            file=sys.stderr,
        )
        return 2

    new_content = "\n".join(HEADER_LINES + final_urls) + "\n"
    if args.dry_run:
        print("Modo --dry-run: no se escribieron cambios.")
        return 0

    current_content = MIRRORS_PATH.read_text(encoding="utf-8")
    if current_content != new_content:
        MIRRORS_PATH.write_text(new_content, encoding="utf-8")
        print(f"Actualizado {MIRRORS_PATH}.")
    else:
        print("Sin cambios en mirrors.txt.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
