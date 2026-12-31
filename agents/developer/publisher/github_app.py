"""One repository, one App. No redirects, proxies, credential helpers or subprocess auth."""
from base64 import b64encode, urlsafe_b64encode
from contextlib import closing, contextmanager
from datetime import datetime
from http.client import HTTPSConnection
import re
import time
from urllib.parse import urlencode

from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding, rsa

from contract import REPO, SHA, decode, encode, need, number

ROOT = "/repos/" + REPO
GIT = "/" + REPO + ".git/"
ZERO = "0" * 40


def b64(data):
    return urlsafe_b64encode(data).rstrip(b"=")


def jwt(pem, app_id):
    key = serialization.load_pem_private_key(pem, password=None)
    need(isinstance(key, rsa.RSAPrivateKey) and key.key_size >= 2048)
    now = int(time.time())
    raw = b64(encode(dict(alg="RS256", typ="JWT"))) + b"." + b64(encode(
        dict(iat=now-60, exp=now+240, iss=str(app_id))))
    return (raw + b"." + b64(key.sign(raw, padding.PKCS1v15(), hashes.SHA256()))).decode()


def request(host, method, path, auth, data=None, mime="application/json"):
    headers = {"Authorization": auth, "User-Agent": "SConnectDevelopment",
               "Content-Type": mime, "Accept": "*/*" if host == "github.com" else "application/vnd.github+json"}
    with closing(HTTPSConnection(host, timeout=15)) as con:
        con.request(method, path, data, headers)
        with con.getresponse() as r:
            raw = r.read(8*1024*1024)
            need(len(raw) < 8*1024*1024, "response")
            return r.status, raw


def api(auth, path, method="GET", value=None, *, missing=False):
    code, raw = request("api.github.com", method, path, "Bearer " + auth,
                        encode(value) if value is not None else None)
    if missing and code == 404:
        return None
    need(code == {"GET": 200, "POST": 201, "PATCH": 200, "DELETE": 204}[method], "github")
    return decode(raw) if raw else None


def packets(body):
    pos = 0
    while pos < len(body):
        size = int(body[pos:pos+4], 16)
        need(size == 0 or 4 <= size <= len(body)-pos)
        yield body[pos+4:pos+size] if size else b""
        pos += size or 4
    need(pos == len(body))


class Github:
    def __init__(self, cfg, token):
        self.cfg, self.token = cfg, token

    def get(self, suffix):
        return api(self.token, ROOT + suffix)

    def repository(self, value):
        need(value["id"] == self.cfg["repo_id"] and value["full_name"] == REPO, "repository")

    def bot(self, value):
        need(value["id"] == self.cfg["developer_id"] and value["type"] == "Bot"
             and value["login"] == self.cfg["slug"] + "[bot]", "bot")

    def ref(self, name):
        row = api(self.token, ROOT + "/git/ref/heads/" + name, missing=True)
        if row is None:
            return None
        need(row["ref"] == "refs/heads/" + name and row["object"]["type"] == "commit"
             and SHA.fullmatch(row["object"]["sha"]), "ref")
        return row["object"]["sha"]

    def source(self, job):
        branch, base, _, tip = job["source"]
        need(self.ref("main") == base, "base_changed")
        if job["role"] == "developer":
            need(self.ref(branch) == tip, "test_changed")
        if job["original_tip"]:
            need(self.ref(branch.rsplit("-r", 1)[0]) == job["original_tip"], "original_changed")
        return self.ref(job["branch"])

    def git_http(self, method, suffix, data=None):
        basic = b64encode(("x-access-token:" + self.token).encode()).decode()
        status, body = request("github.com", method, GIT + suffix, "Basic " + basic,
                               data, "application/x-git-receive-pack-request")
        need(status == 200, "transport")
        return body

    def advertise(self, job):
        advertisement = self.git_http("GET", "info/refs?service=git-receive-pack")
        rows = list(packets(advertisement))
        need(rows[:2] == [b"# service=git-receive-pack\n", b""] and rows[-1] == b"")
        rows[2], capabilities = rows[2].split(b"\0", 1)
        need(b"report-status" in capabilities.split())
        refs = {}
        for row in rows[2:-1]:
            sha, ref = row.rstrip(b"\n").split(b" ", 1)
            need(ref not in refs)
            refs[ref] = sha.decode("ascii")
        need(refs[b"refs/heads/main"] == job["base_sha"]
             and refs.get(("refs/heads/" + job["branch"]).encode()) == job["old_sha"], "stale_ref")

    def push(self, job, pack):
        # receive-pack performs a server-side old-OID compare-and-swap, including create-only zero.
        ref = ("refs/heads/" + job["branch"]).encode()
        line = f"{job['old_sha'] or ZERO} {job['head_sha']} ".encode() + ref + b"\0report-status\n"
        payload = b"%04x" % (len(line)+4) + line + b"0000" + pack
        rows = list(packets(self.git_http("POST", "git-receive-pack", payload)))
        need(rows == [b"unpack ok\n", b"ok " + ref + b"\n", b""], "push_unconfirmed")

    def pull(self, job, head):
        query = urlencode(dict(state="all", head="xxxxdxc:" + job["branch"], per_page=100))
        rows = self.get("/pulls?" + query)
        need(isinstance(rows, list) and len(rows) <= 1, "duplicate")
        if not rows:
            return None
        n = rows[0]["number"]
        need(number(n))
        row = self.get(f"/pulls/{n}")
        self.bot(row["user"])
        need(row["number"] == n and row["state"] == "open" and row["merged"] is False
             and row["draft"] is False and row["base"]["ref"] == "main"
             and row["base"]["sha"] == job["base_sha"] and row["head"]["ref"] == job["branch"]
             and row["head"]["sha"] == head, "pr_identity")
        for end in ("head", "base"):
            self.repository(row[end]["repo"])
        return dict(number=n, title=row["title"], body=row["body"])

    def publish_pr(self, job):
        pr = job["pr"]
        body = dict(title=pr["title"], body=pr["body"])
        if pr["number"] is None:
            row = api(self.token, ROOT + "/pulls", "POST",
                      dict(body, base="main", head=job["branch"], maintainer_can_modify=False))
        else:
            row = api(self.token, ROOT + "/pulls/" + str(pr["number"]), "PATCH", body)
            need(row["number"] == pr["number"])
        need(number(row["number"]))
        return row["number"]

    def checks(self, head, rules):
        page = self.get("/commits/" + head + "/check-runs?filter=latest&per_page=100")
        rows = page["check_runs"]
        need(len(rows) == page["total_count"] < 100, "ci_incomplete")
        result = {}
        for name, rule in rules.items():
            if rule["association"] != "head_sha":
                result[name] = "await_tested_sha"
                continue
            found = [r for r in rows if r["name"] == name]
            if not found:
                result[name] = "pending"
                continue
            row, = found
            need(row["app"]["id"] == rule["app_id"] and row["head_sha"] == head and number(row["id"]),
                 "ci_identity")
            result[name] = "pending"
            if row["status"] == "completed":
                result[name] = "success" if row["conclusion"] == "success" else "not_passed"
        return result


@contextmanager
def session(c, pem, write, guard):
    app, installation = c["app_id"], c["installation_id"]
    auth = jwt(pem, app)
    identity = api(auth, "/app")
    need(identity["id"] == app and identity["slug"] == c["slug"], "app")
    inst = api(auth, ROOT + "/installation")
    need(inst["id"] == installation and inst["app_id"] == app and inst["suspended_at"] is None
         and inst["repository_selection"] == "selected" and inst["account"]["login"] == "xxxxdxc", "installation")
    permissions = dict(contents="write" if write else "read", pull_requests="write" if write == "developer"
                       else "read", checks="read")
    guard()
    data = api(auth, f"/app/installations/{installation}/access_tokens", "POST",
               dict(repository_ids=[c["repo_id"]], permissions=permissions))
    token = data["token"]
    need(re.fullmatch("[A-Za-z0-9._-]+", token), "credential")
    try:
        expires = datetime.fromisoformat(data["expires_at"].replace("Z", "+00:00")).timestamp()
        need(time.time() < expires <= time.time()+3660
             and data["permissions"] in (permissions, dict(permissions, metadata="read")), "token_scope")
        gh = Github(c, token)
        repos = api(token, "/installation/repositories?per_page=2")
        need(repos["total_count"] == len(repos["repositories"]) == 1, "token_scope")
        gh.repository(repos["repositories"][0])
        gh.repository(gh.get(""))
        gh.bot(api(token, "/users/" + c["slug"] + "%5Bbot%5D"))
        yield gh
    finally:
        api(token, "/installation/token", "DELETE")
