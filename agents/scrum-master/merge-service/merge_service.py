"""Single request from the SID-checked Windows service. No production write transport."""
from contextlib import closing
from http.client import HTTPConnection
import os
from pathlib import Path
import re
import sqlite3
import sys
import time

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE.parent / "evidence-reader"), str(HERE.parent / "s1"),
                str(HERE.parents[2] / "script/governance")]
import delivery
import protection
import resume
from delivery import digest, encode, sha, text
from reader_sources import GitHub, REPO, checked, decode, instant, raw, require, same

FIELDS = {"pr", "head_sha", "base_sha", "tested_sha", "build_id", "artifact_hash"}


def candidate(q):
    require(set(q) == FIELDS and type(q["pr"]) is int and 0 < q["pr"] < 2**31
            and all(sha(q[k]) for k in ("head_sha", "base_sha", "tested_sha"))
            and q["head_sha"] != q["base_sha"]
            and re.fullmatch("sha256:[a-f0-9]{64}", q["artifact_hash"])
            and re.fullmatch("S[1-4]-B[1-9][0-9]*-" + q["tested_sha"][:7], q["build_id"]))
    return dict(q, sprint=q["build_id"][:2])


def live(gh, c):
    pr = gh.pull(c)
    require(pr["merged"] is False and pr["mergeable"] is True and pr["mergeable_state"] == "clean"
            and pr["auto_merge"] is None and pr["user"]["login"] != gh.cfg["actor"]
            and re.fullmatch("feat/[a-z0-9-]+", pr["head"]["ref"])
            and gh.branch("main") == gh.main == c["base_sha"])
    return pr


def integration(gh, c, pr, tree):
    tested = c["tested_sha"]
    commit = gh.get("/git/commits/" + tested)
    require(commit["sha"] == tested and sha(tree) and commit["tree"]["sha"] == tree)
    if tested == c["head_sha"]:
        compare = gh.get(f"/compare/{c['base_sha']}...{tested}")
        require(compare["status"] == "ahead" and compare["merge_base_commit"]["sha"] == c["base_sha"])
    else:
        require(pr["merge_commit_sha"] == tested and
                [p["sha"] for p in commit["parents"]] == [c["base_sha"], c["head_sha"]])


def guard(gh):
    cfg = gh.cfg
    repo = gh.get("")
    require(repo["id"] == cfg["repo_id"] and repo["full_name"] == REPO
            and repo["delete_branch_on_merge"] is False and repo["allow_auto_merge"] is False
            and repo["allow_merge_commit"] is True)
    facts, classic = protection.inspect(gh.get, {n: r["app_id"] for n, r in cfg["checks"].items()}, cfg)
    if facts["reasons"]:
        raise protection.Denied(facts)
    require(facts["mode"] == "ruleset" and cfg["guard"]["decision"] == "approved")
    if classic is not None:
        gh.classic(classic)
    same(decode(raw(gh.control / "main-guard.json")), cfg["guard"])
    return facts["snapshot_sha256"]


def verify(cfg, gh, c):
    """Use delivery's request digests, nonces and per-stage proofs. Never take a snapshot from IPC."""
    control = gh.control
    folder = control / "reader-state" / c["sprint"]
    reader = cfg["delivery"]
    require(checked(Path(reader["reader"])).suffix.lower() == ".exe")
    ctx = decode(raw(control / "dialogue-current.json"))
    same(ctx["candidate"], c)
    same(ctx["pr"], {k: c[k] for k in ("pr", "head_sha", "base_sha")})
    require(ctx["sprint"] == c["sprint"] and ctx["rules_sha"] == cfg["rules_sha"])
    inventory = digest(raw(folder / "index.json"))
    report = delivery.verify(reader, "report", ctx, "independent-qa freeze acceptance-host")
    require(report["merged_sha"] is None and report["dialogue_status"] == "passed")
    offer = report["offer"]
    same(offer["candidate"], c)
    ctx.update(probe=offer["probe"], report_sha256=digest(encode(report["handoff"])))
    same(offer["report_sha256"], ctx["report_sha256"])
    signed = delivery.verify(reader, "acceptance", ctx, "latest-human-original")
    record = signed["acceptance"]
    pin = signed["proofs"]["latest-human-original"]
    ref = signed["original_acceptance_ref"]
    require(ref == pin["ref"] == "dialogue/" + record["record_id"]
            and pin["sha256"] == "sha256:" + record["record_id"]
            and record["reviewer_ref"] == cfg["acceptance_reviewer"] and record["decision"] == "passed")
    ctx["acceptance_ref"] = ref
    verified = delivery.verify(reader, "merge", ctx, "merge-authorization protection required-ci version-lock")
    same(verified["github_sha256"], digest(encode(gh.cfg)))
    snap, proofs = verified["snapshot"], verified["proofs"]
    same(snap["candidate"], c)
    same(snap["acceptance"], record)
    require(snap["policy_ref"] == gh.cfg["guard"]["ref"] and snap["kind"] == "formal"
            and snap["original_acceptance_ref"] == ref
            and snap["actor"] == gh.cfg["actor"] and snap["qa"]["reviewer_ref"] == cfg["qa_reviewer"]
            and type(snap["qa"]["blocking_defects_open"]) is int and snap["qa"]["blocking_defects_open"] == 0
            and snap["qa"]["smoke"] == "passed"
            and snap["qa"]["regression"] == "passed" and snap["qa"]["report_ref"] == ctx["parent"]["evidence_ref"]
            and snap["test_sha"] == ctx["red"]["test_sha"] and snap["review"]["evidence_ref"] == ctx["review_ref"]
            and snap["exclusive_host_verified"] is True and len({ref, ctx["start_ref"], snap["merge_authorization_ref"]}) == 3)
    resume.gate("merge", snap)
    lock = raw(folder / "writer.json")
    same(digest(lock), proofs["version-lock"]["sha256"])
    lease = decode(lock)
    require(lease["installation_id"] == snap["exclusive_writer_installation_id"] == gh.cfg["installation_id"]
            and lease["exclusive"] is True and lease["expected_head"] == c["head_sha"]
            and lease["base"] == c["base_sha"] and lease["authorization_ref"] == snap["merge_authorization_ref"]
            and lease["start"] <= time.time() < lease["expires"])
    ci = raw(folder / "ci.json")
    same(digest(ci), proofs["required-ci"]["sha256"])
    return dict(snapshot=snap, proofs=proofs, ci=decode(ci), inventory=inventory, end=min(
        lease["expires"], offer["end"], ctx["probe"]["expires"], instant(snap["observed_at"]) + 90))


def fence(control, c, first):
    """Catch local revocations while the last GitHub reads were in flight."""
    root = control / "reader-state" / c["sprint"]
    build = root / "builds" / c["build_id"]
    inventory = raw(root / "index.json")
    same(digest(inventory), first["inventory"])
    require(time.time() < decode(inventory)["expires"] and not os.path.lexists(root / "withdrawn")
            and not os.path.lexists(build / "withdrawn"))
    same(digest(raw(root / "writer.json")), first["proofs"]["version-lock"]["sha256"])
    folder = checked(control / "dialogue" / c["sprint"], True)
    events = sorted(folder.iterdir())
    require(0 < len(events) <= 1000 and events[-1].name == f"{len(events):06}.json")
    same(digest(raw(events[-1])), "sha256:" + first["snapshot"]["latest_record_id"])


def confirm(gh, intent):
    """A PUT response, closed PR or old success alone cannot settle an intent."""
    c = intent["candidate"]
    pr = gh.pull(c)
    require(pr["merged"] is True and pr["head"]["ref"] == intent["source"]
            and gh.cfg["actor"] == intent["actor"] and gh.cfg["actor_id"] == intent["actor_id"])
    oid = pr["merge_commit_sha"]
    commit = gh.get("/git/commits/" + oid)
    require(commit["sha"] == oid and commit["tree"]["sha"] == intent["tree"]
            and [p["sha"] for p in commit["parents"]] == [c["base_sha"], c["head_sha"]]
            and gh.branch(intent["source"]) == c["head_sha"] and gh.branch("main") == oid)
    return dict(status="merged", merge_sha=oid)


def settle(db, gh, key, intent, expected=None):
    try:
        result = confirm(gh, intent)
        require(expected is None or expected == result["merge_sha"])
    except Exception:
        return dict(status="denied", reason="reconciliation_required")
    with db:
        db.execute("UPDATE attempts SET result=? WHERE candidate=? AND result IS NULL", (encode(result), key))
    return result


def rehearsal(port, number, head):
    # No URL, bearer credential or method supplied by the client. Even a
    # developer invoking this function directly can only reach IPv4 loopback.
    require(type(port) is int and 1024 <= port <= 65535 and type(number) is int and number > 0 and sha(head))
    with closing(HTTPConnection("127.0.0.1", port, timeout=12)) as conn:
        conn.request("PUT", f"/repos/{REPO}/pulls/{number}/merge",
                     encode(dict(sha=head, merge_method="merge")),
                     {"Authorization": "Bearer simulation", "Content-Type": "application/json"})
        response = conn.getresponse()
        require(response.status == 200)
        return decode(response.read(4096))


def decide(cfg, q, token, *, rehearsal_port=None):
    """Only the isolated integration harness supplies a loopback port."""
    require(cfg["enable_merge"] is False and text(token) and (rehearsal_port is None or token == "fixture"))
    c = candidate(q)
    github = cfg["github"]
    require(all(type(github[k]) is int and github[k] > 0 for k in (
        "actor_id", "developer_id", "architect_id", "writer_app_id", "installation_id", "repo_id"))
        and len({github[k] for k in ("actor_id", "developer_id", "architect_id")}) == 3
        and github["actor"] == cfg["app_slug"] + "[bot]"
        and len({cfg["acceptance_reviewer"], cfg["qa_reviewer"], github["actor"]}) == 3)
    control = checked(Path(cfg["control"]), True)
    gh = GitHub(github, control, installation_token=token)
    state = checked(Path(cfg["state_directory"]), True)
    key = digest(encode(c))
    with closing(sqlite3.connect(state / "attempts.sqlite", timeout=0)) as db:
        db.execute("PRAGMA synchronous=FULL")
        db.execute("CREATE TABLE IF NOT EXISTS attempts(candidate TEXT PRIMARY KEY, authorization TEXT UNIQUE,"
                   "intent BLOB NOT NULL, result BLOB)")
        db.execute("BEGIN IMMEDIATE")
        row = db.execute("SELECT candidate,intent,result FROM attempts WHERE result IS NULL OR candidate=? "
                         "ORDER BY result IS NULL DESC LIMIT 1", (key,)).fetchone()
        if row:
            if row[0] != key or rehearsal_port is None:
                return dict(status="denied", reason="reconciliation_required")
            saved = decode(row[1])
            same(saved["candidate"], c)
            expected = decode(row[2])["merge_sha"] if row[2] else saved.get("returned_sha")
            return settle(db, gh, key, saved, expected)

        pr = live(gh, c)
        policy = guard(gh)
        first = verify(cfg, gh, c)
        snap = first["snapshot"]
        tree = snap["integration"]["tree_sha"]
        integration(gh, c, pr, tree)
        review, (checks, ci) = gh.protection(c, pr, first["ci"], snap["review"]["github_review_id"])
        same(checks, snap["required_checks"])
        same(ci, snap["ci"])
        require(review["user"]["login"] == snap["review"]["reviewer_ref"]
                and review["submitted_at"] == snap["review"]["at"] and pr["user"]["login"] == snap["pr_author"])
        # A second fresh Reader process checks both latest decisions and the
        # original QA, source, CI and writer records after the independent reads.
        same(first, verify(cfg, gh, c))
        same(policy, guard(gh))
        same(live(gh, c), pr)
        same(decode(raw(control / "main-guard.json")), github["guard"])
        fence(control, c, first)
        require(time.time() + 15 < first["end"])
        if rehearsal_port is None:
            return dict(status="verified_dry_run")
        intent = dict(candidate=c, actor=github["actor"], actor_id=github["actor_id"], tree=tree,
                      source=pr["head"]["ref"], policy=policy, proofs=first["proofs"], at=time.time(),
                      acceptance=snap["original_acceptance_ref"], authorization_ref=snap["merge_authorization_ref"])
        db.execute("INSERT INTO attempts VALUES(?,?,?,NULL)",
                   (key, digest(encode(intent["authorization_ref"])), encode(intent)))
        db.commit()  # Future requests can reconcile, never dispatch this authorization again.
        expected = None
        try:
            result = rehearsal(rehearsal_port, c["pr"], c["head_sha"])
            if result["merged"] is True and sha(result["sha"]):
                expected = result["sha"]
        except Exception:
            pass  # dropped reply or rejection: only the authoritative reads below can confirm it
        if expected:
            # A contradictory success response is durable too. Never forget
            # its SHA merely because the next request has no PUT response.
            with db:
                db.execute("UPDATE attempts SET intent=? WHERE candidate=?",
                           (encode(dict(intent, returned_sha=expected)), key))
        return settle(db, gh, key, intent, expected)


def main():
    try:
        require(len(sys.argv) == 1)
        msg = decode(sys.stdin.buffer.read(1048577))
        cfg = msg["config"]
        require(Path(cfg["python"]) == Path(sys.executable))
        # Child processes inherit no ambient CLI credentials, profiles, or proxy overrides.
        for name in list(os.environ):
            if name.upper() not in {"SYSTEMROOT", "WINDIR", "USERPROFILE", "LOCALAPPDATA", "APPDATA", "TEMP", "TMP"}:
                del os.environ[name]
        os.environ["PATH"] = os.pathsep.join([str(Path(cfg["pwsh"]).parent), str(Path(sys.executable).parent),
                                              str(Path(os.environ["SYSTEMROOT"]) / "System32")])
        os.chdir(HERE)
        q = decode(msg["request"].encode())
        c = candidate(q)
        root = checked(Path(cfg["control"]) / "reader-state" / c["sprint"], True)
        os.environ.update(SC_ACCEPTANCE_DIR=str(root / "builds" / c["build_id"]),
                          SC_ACCEPTANCE_PLAN_SHA256=decode(raw(root / "index.json"))["approved_qa_plan"])
        result = decide(cfg, q, msg["read_token"])
    except protection.Denied as blocked:
        result = dict(status="denied", reason="protection_denied", reasons=blocked.facts["reasons"])
    except delivery.Blocked:
        result = dict(status="denied", reason="evidence_denied")
    except Exception:
        result = dict(status="denied", reason="verification_failed")
    sys.stdout.buffer.write(encode(result))


if __name__ == "__main__":
    main()
