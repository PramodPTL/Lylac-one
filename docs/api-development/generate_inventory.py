"""Rebuilds API_INVENTORY.md from the source.  Run from the repository root:

    python docs/api-development/generate_inventory.py

This reads the text of the controllers and the two frontends. It does not run anything, so
"Role check" shows calls made in the controller method itself; a check made deeper (in a facade)
is not seen, and a frontend path built from several variables may not be matched.
"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
API = ROOT / "Lylac-one-api/sm-shop/src/main/java/com/salesmanager/shop/store/api"
OUT = Path(__file__).with_name("API_INVENTORY.md")
VERBS = ("GET", "POST", "PUT", "PATCH", "DELETE")
MAPPING = re.compile(r"@(Get|Post|Put|Patch|Delete|Request)Mapping\b")


def balanced(text, start, opening="(", closing=")"):
    """Index just after the bracket that closes the one at text[start]."""
    depth, i, quote = 0, start, None
    while i < len(text):
        c = text[i]
        if quote:
            if c == "\\":
                i += 1
            elif c == quote:
                quote = None
        elif c in "\"'":
            quote = c
        elif c == opening:
            depth += 1
        elif c == closing:
            depth -= 1
            if depth == 0:
                return i + 1
        i += 1
    return len(text)


def strip_comments(text):
    pattern = re.compile(r'("(?:\\.|[^"\\\n])*")|//[^\n]*|/\*.*?\*/', re.S)
    return pattern.sub(lambda m: m.group(1) or "", text)


def paths_of(args):
    if not args:
        return [""]
    # a brace list of strings; the strings themselves may hold braces, as in {"/store/{code}"}
    listed = r'\{\s*(?:"[^"]*"\s*,?\s*)*\}'
    named = re.search(rf'\b(?:value|path)\s*=\s*({listed}|"[^"]*")', args)
    if named:
        return re.findall(r'"([^"]*)"', named.group(1))
    head = args.strip()
    first = re.match(rf'{listed}|"[^"]*"', head)
    if first:
        return re.findall(r'"([^"]*)"', first.group(0))
    return [""]


def join(base, path):
    full = "/" + "/".join(p.strip("/") for p in (base, path) if p.strip("/"))
    return full + ("/" if path.endswith("/") and len(path) > 1 else "")


def auth_of(path):
    if "/private/" in path + "/":
        return "admin"
    if "/auth/" in path + "/":
        return "customer"
    return "public"


def endpoints():
    for file in sorted(API.rglob("*.java")):
        text = strip_comments(file.read_text(encoding="utf-8")).replace("public @ResponseBody ", "public ")
        declaration = re.search(r"\bclass\s+(\w+)", text)
        if not declaration or not re.search(r"@(Rest)?Controller\b(?!Advice)", text[: declaration.start()]):
            continue
        name = declaration.group(1)
        base = ""
        for m in MAPPING.finditer(text[: declaration.start()]):
            if text[m.end() : m.end() + 1] == "(":
                base = (paths_of(text[m.end() + 1 : balanced(text, m.end()) - 1]) or [""])[0]
        for m in MAPPING.finditer(text, declaration.start()):
            args, after = "", m.end()
            if text[after : after + 1] == "(":
                after = balanced(text, m.end())
                args = text[m.end() + 1 : after - 1]
            verbs = [m.group(1).upper()] if m.group(1) != "Request" else re.findall(r"RequestMethod\.(\w+)", args)
            signature = re.compile(r"\n\s*(?:public|protected|private)?\s*([\w<>\[\], ?.]+?)\s+(\w+)\s*\(").search(text, after)
            if not signature:
                continue
            open_paren = signature.end() - 1
            params_end = balanced(text, open_paren)
            params = text[open_paren:params_end]
            brace = text.find("{", params_end)
            body = text[brace : balanced(text, brace, "{", "}")]
            request = re.search(r"@RequestBody\s+(?:final\s+)?([\w<>\[\]]+)", params) or re.search(
                r"([\w<>]+)\s+\w+\s*,?[^,]*@RequestBody", params)
            query = re.findall(r'@RequestParam\s*(?:\(\s*(?:value\s*=\s*|name\s*=\s*)?"(\w+)")?[^)]*\)?', params)
            roles = sorted(set(re.findall(r'(?:GROUP_|")(SUPERADMIN|ADMIN_RETAILER|ADMIN_RETAIL|ADMIN_CATALOGUE|ADMIN_ORDER|ADMIN_CONTENT|ADMIN_STORE|ADMIN)\b', body)))
            checks = []
            if roles:
                checks.append("roles: " + ", ".join(roles))
            if re.search(r"authorizedStore|validateUserPermission|authorizeStore", body):
                checks.append("store ownership")
            calls = sorted(set(f"{a}.{b}" for a, b in re.findall(r"\b(\w+(?:Facade|Service)\w*)\.(\w+)\(", body)
                               if a not in ("userFacade", "authorizationUtils")))
            for verb in verbs or ["ANY"]:
                for path in paths_of(args):
                    full = join(base, path)
                    yield {
                        "controller": name, "method": signature.group(2), "verb": verb, "path": full,
                        "auth": auth_of(full), "checks": "; ".join(checks),
                        "store": "yes" if "MerchantStore " in params else "",
                        "request": request.group(1) if request else "",
                        "query": ", ".join(q for q in query if q),
                        "response": signature.group(1).strip(),
                        "calls": ", ".join(calls[:3]) + (" …" if len(calls) > 3 else ""),
                        "deprecated": "/v0/" in file.as_posix() or "@Deprecated" in text[max(0, m.start() - 200) : after + 100],
                    }


def consumer_paths(folder):
    """(verb or None, path segments, file) for every API path written in a frontend."""
    found = []
    literal = r"""(?:'[^'\n]*'|"[^"\n]*"|`[^`]*`)"""
    chain = re.compile(rf"({literal}(?:\s*\+\s*(?:{literal}|[\w.$\[\]()]+))*)")
    for file in folder.rglob("*.ts*"):
        if re.search(r"\.(spec|test)\.tsx?$", file.name):
            continue
        text = re.sub(r"(?m)^\s*//.*$", "", file.read_text(encoding="utf-8"))
        for m in chain.finditer(text):
            parts = re.findall(rf"{literal}|[\w.$\[\]()]+", m.group(1))
            value = "".join(p[1:-1] if p[0] in "'\"`" else "{}" for p in parts)
            value = re.sub(r"\$\{(?:[^{}]|\{[^{}]*\})*\}", "{}", value)
            start = re.search(r"/?(?:api/)?v[12]/", value)
            if not start or start.start() > 2:
                continue
            value = re.split(r"[?&]", value[start.start():])[0]
            value = re.sub(r"(?<!/)\{\}$", "", value)
            segments = [s for s in value.split("/") if s]
            if segments and segments[0] != "api":
                segments.insert(0, "api")
            verb = re.findall(r"\.(get|post|put|patch|delete)\b", text[max(0, m.start() - 90) : m.start()])
            found.append((verb[-1].upper() if verb else None, segments, file.name))
    return found


def used_by(endpoint, consumers):
    segments = [s for s in endpoint["path"].split("/") if s]
    for verb, other, _ in consumers:
        if verb and endpoint["verb"] != "ANY" and verb != endpoint["verb"]:
            continue
        if len(other) != len(segments):
            continue
        literal_match = all(a == b or a.startswith("{") or "{}" in b for a, b in zip(segments, other))
        # a path variable on the caller's side must not stand in for a fixed word such as "unique"
        if literal_match and sum(a == b for a, b in zip(segments, other)) >= 3:
            return True
    return False


def main():
    rows = list(endpoints())
    admin = consumer_paths(ROOT / "Lylac-one-admin-web/src/app")
    shop = consumer_paths(ROOT / "Lylac-One_Frontend/src")
    for row in rows:
        row["by"] = [n for n, c in (("admin", admin), ("storefront", shop)) if used_by(row, c)]
    duplicates = {}
    for row in rows:
        duplicates.setdefault((row["verb"], re.sub(r"\{[^}]*\}", "{}", row["path"].rstrip("/"))), []).append(row)
    out = [
        "# API inventory",
        "",
        "Generated by [generate_inventory.py](generate_inventory.py); do not edit by hand. Read its docstring for what it cannot see.",
        "",
        "- **Auth** comes from the path: `/private` needs an admin token, `/auth` a customer token, anything else is public.",
        "- **Role check** is what the controller method itself checks. Empty on an admin route means any signed-in admin who passes the store check of `?store=`, unless a facade checks more.",
        "- **Store** `yes`: the method takes the store from `?store=`, which on `/private` paths is authorized for the caller.",
        "- **Used by** empty: no matching path found in either frontend. That is not proof the endpoint is unused (other clients, built paths).",
        "- Behaviour (working, partial, broken) is not derived here; see [API_REQUIREMENTS_MATRIX.md](API_REQUIREMENTS_MATRIX.md) and [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md).",
        "",
        f"Totals: {len(rows)} routes (method and path); "
        + ", ".join(f"{sum(r['auth'] == a for r in rows)} {a}" for a in ("public", "customer", "admin"))
        + f"; {sum(bool(r['by']) for r in rows)} matched to a frontend.",
        "",
    ]
    repeated = {k: v for k, v in duplicates.items() if len({(r['controller'], r['method']) for r in v}) > 1}
    out += ["## Same method and path declared more than once", ""]
    out += [f"- `{k[0]} {k[1]}`: " + ", ".join(f"{r['controller']}.{r['method']}" for r in v) for k, v in sorted(repeated.items())] or ["None."]
    by_controller = {}
    for row in rows:
        by_controller.setdefault(row["controller"], []).append(row)
    for controller in sorted(by_controller):
        out += ["", f"## {controller}", "",
                "| Route | Auth | Role check | Store | Request | Response | Calls | Used by |",
                "|---|---|---|---|---|---|---|---|"]
        for r in by_controller[controller]:
            request = ", ".join(x for x in (r["request"], f"query: {r['query']}" if r["query"] else "") if x)
            note = " (deprecated)" if r["deprecated"] else ""
            out.append(f"| `{r['verb']} {r['path']}`{note} | {r['auth']} | {r['checks']} | {r['store']} | {request} | "
                       f"`{r['response']}` | {r['calls']} | {', '.join(r['by'])} |")
    OUT.write_text("\n".join(out) + "\n", encoding="utf-8", newline="\n")
    print(out[9])


main()
