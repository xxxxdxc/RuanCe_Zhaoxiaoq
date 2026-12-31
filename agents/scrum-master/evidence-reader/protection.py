"""Read-only main guard inventory. Public mode never loads the SM config or a token."""
import json
from datetime import datetime, timezone
from pathlib import Path
import sys

if __name__ == "__main__":
    sys.path[:0] = [str(Path(__file__).resolve().parent), str(Path(__file__).resolve().parents[1] / "s1"),
                    str(Path(__file__).resolve().parents[3] / "script/governance")]

from reader_sources import REPO, ResponseError, instant, request, require, same
from delivery import digest, encode

RULESET = 30403140
HISTORY = "/history?per_page=100"
ACTIONS = 15368
CONTEXTS = ("foundation", "shell", "powershell", "java")
RULES = "/rules/branches/main?per_page=100"
DETAIL = f"/rulesets/{RULESET}"
CLASSIC = "/branches/main/protection"


class Denied(ValueError):
    def __init__(self, facts):
        self.facts = facts
        super().__init__("protection not verified")


def equal(a, b):
    return encode(a) == encode(b)


def revision(date):
    at = datetime.fromisoformat(date.replace("Z", "+00:00"))
    if not at.tzinfo:
        raise ValueError
    return at.astimezone(timezone.utc).isoformat()


def version(read, detail, label):
    # A republish with identical content still gets a new history ID.
    history = read(f"/rulesets/{detail['id']}" + HISTORY, label + "_history")
    if not isinstance(history, list) or not history or len(history) >= 100:
        raise ValueError
    ids = [row["version_id"] for row in history]
    if (any(type(i) is not int or i <= 0 for i in ids)
            or ids != sorted(set(ids), reverse=True)):
        raise ValueError
    record = read(f"/rulesets/{detail['id']}/history/{ids[0]}", label + "_version")
    same(record["version_id"], ids[0])
    # GitHub's historical state has a null updated_at. Compare the policy
    # fields to live detail and the live timestamp to the independent pin.
    for field in ("id", "source", "source_type", "target", "conditions", "enforcement",
                  "rules", "bypass_actors", "current_user_can_bypass"):
        same(record["state"][field], detail[field])
    return dict(version_id=ids[0], updated_at=revision(detail["updated_at"]))


def scope(detail, number):
    return (equal(detail["id"], number) and detail["source_type"] == "Repository"
            and detail["source"] == REPO and detail["target"] == "branch"
            and detail["enforcement"] == "active" and equal(detail["conditions"],
            {"ref_name": {"include": ["refs/heads/main"], "exclude": []}}))


def row_for(rule, number):
    return dict(rule, ruleset_source_type="Repository", ruleset_source=REPO, ruleset_id=number)


def approval_time(policy):
    approved = instant(policy["approved_at"])
    require(policy["decision"] == "approved" and instant(policy["updated_at"]) <= approved)
    if policy.get("writer"):
        require(instant(policy["writer"]["updated_at"]) <= approved)
    return approved


def inspect(get, registered, cfg=None):
    """Never use the service's actor as a bypass on the quality guard."""
    reasons, readings = [], {}
    facts = dict(repository=REPO, branch="main", reasons=reasons)
    cfg = cfg or {}
    policy = cfg.get("guard")

    def read(path, label):
        try:
            value = get(path)
            readings[label] = value
            facts[label + "_http"] = 200
            if value is None:
                reasons.append(label + "_empty")
            return value
        except ResponseError as error:
            facts[label + "_http"] = error.status
            if label != "classic" or error.status != 404:
                reasons.append(label + "_unreadable")
            return None

    rows = read(RULES, "effective")
    classic = read(CLASSIC, "classic")
    if rows == []:
        if classic is None:
            reasons.append("no_verified_main_protection")
        if policy is not None:
            reasons.append("approved_guard_missing")
        facts["mode"] = "classic" if classic is not None else "unverified"
    elif not isinstance(rows, list) or len(rows) >= 100:
        facts["mode"] = "unverified"
        reasons.append("effective_rules_unverified")
    else:
        facts["mode"] = "ruleset"
        detail = read(DETAIL, "detail")
        try:
            guard = [r for r in rows if r["type"] != "update"]
            updates = [r for r in rows if r["type"] == "update"]
            check_ruleset(guard, detail, registered, facts)
            if not policy:
                reasons.append("unapproved_ruleset_revision")
                if "bypass_actors" in detail and "current_user_can_bypass" in detail:
                    facts.update(version(read, detail, "guard"))
            else:
                actual = version(read, detail, "guard")
                facts.update(actual)
                if not (policy["decision"] == "approved" and isinstance(policy["ref"], str) and policy["ref"].strip()
                        and equal(policy["version_id"], actual["version_id"])
                        and revision(policy["updated_at"]) == actual["updated_at"]
                        and policy["semantics_sha256"] == facts["semantics_sha256"]):
                    reasons.append("unapproved_ruleset_revision")
                else:
                    approval_time(policy)
            # The writer ACL must be distinct from the non-bypassable guard.
            writer = policy and policy.get("writer")
            if writer:
                number = writer["id"]
                app = cfg["writer_app_id"]
                if type(number) is not int or number <= 0 or number == RULESET or type(app) is not int or app <= 0:
                    raise ValueError
                acl = read(f"/rulesets/{number}", "writer")
                rule = dict(type="update", parameters=dict(update_allows_fetch_and_merge=False))
                if (classic is not None or not scope(acl, number) or not equal(acl["rules"], [rule])
                        or not equal(updates, [row_for(rule, number)])
                        or not equal(acl["bypass_actors"], [
                            dict(actor_id=app, actor_type="Integration", bypass_mode="pull_request")])
                        or not equal(version(read, acl, "writer"),
                                     dict(version_id=writer["version_id"], updated_at=revision(writer["updated_at"])))):
                    reasons.append("writer_acl_unverified")
            elif classic is None or updates:
                reasons.append("ruleset_has_no_exclusive_update_restriction")
        except (KeyError, TypeError, ValueError, AttributeError, OverflowError):
            reasons.append("malformed_ruleset")
    facts["snapshot_sha256"] = digest(encode(readings))
    return facts, classic


def check_ruleset(rows, detail, registered, facts):
    errors = facts["reasons"]
    facts["ruleset_id"] = RULESET
    facts["effective_types"] = sorted(r["type"] for r in rows if r.get("type") in {
        "deletion", "non_fast_forward", "pull_request", "required_status_checks"})
    if not scope(detail, RULESET) or not all(
            r["ruleset_source_type"] == "Repository" and r["ruleset_source"] == REPO
            and equal(r["ruleset_id"], RULESET) for r in rows):
        errors.append("wrong_scope_or_source")
    else:
        facts["source_verified"] = True
    if detail.get("current_user_can_bypass") != "never":
        errors.append("bypass_unverified")
    if "bypass_actors" not in detail:
        errors.append("bypass_actors_not_visible")
    elif not equal(detail["bypass_actors"], []):
        errors.append("bypass_not_empty")

    def by_type(items):
        return {r["type"]: r.get("parameters") for r in items}

    effective, rules = by_type(rows), by_type(detail["rules"])
    expected = {"deletion", "non_fast_forward", "pull_request", "required_status_checks"}
    if (set(effective) != expected or len(rows) != len(detail["rules"]) or len(rows) != len(expected)
            or not equal(effective, rules)
            or any(set(r) != ({"type"} if r["type"] in {"deletion", "non_fast_forward"}
                              else {"type", "parameters"}) for r in detail["rules"])
            or not equal(sorted(rows, key=lambda r: r["type"]),
                         sorted([row_for(r, RULESET) for r in detail["rules"]], key=lambda r: r["type"]))):
        errors.append("missing_duplicate_or_different_rules")
        return
    review, checks = effective["pull_request"], effective["required_status_checks"]
    if not equal(review, dict(required_approving_review_count=1, dismiss_stale_reviews_on_push=True,
                              required_reviewers=[], require_code_owner_review=False, require_last_push_approval=True,
                              required_review_thread_resolution=True, require_extra_approval_for_unattributed_changes=True,
                              allowed_merge_methods=["merge"])):
        errors.append("review_policy_changed")
    else:
        facts["review_policy"] = review
    entries = checks["required_status_checks"]
    required = {c["context"]: c["integration_id"] for c in entries}
    approved = dict.fromkeys(CONTEXTS, ACTIONS)
    if (set(checks) != {"strict_required_status_checks_policy", "do_not_enforce_on_create", "required_status_checks"}
            or any(set(c) != {"context", "integration_id"} for c in entries)
            or checks["strict_required_status_checks_policy"] is not True or checks["do_not_enforce_on_create"] is not False
            or len(entries) != len(required) or not equal(required, approved)):
        errors.append("required_checks_changed")
    else:
        facts["strict_checks"] = required
    if not equal(registered, required):
        errors.append("runner_registry_mismatch")
    # Canonical semantics are order-insensitive only for these named sets.
    canonical = dict(rules, required_status_checks=dict(checks, required_status_checks=required))
    facts["semantics_sha256"] = digest(encode(canonical))
    facts["constraints_verified"] = not any(r in errors for r in (
        "review_policy_changed", "required_checks_changed", "runner_registry_mismatch",
        "wrong_scope_or_source", "unapproved_ruleset_revision"))


def main():
    if len(sys.argv) != 1:
        return 2

    def get(path):
        return request(None, "/repos/" + REPO + path)

    try:
        before = get("/git/ref/heads/main")
        first, _ = inspect(get, dict.fromkeys(CONTEXTS, ACTIONS))
        second, _ = inspect(get, dict.fromkeys(CONTEXTS, ACTIONS))
        same(first, second)
        same(before, get("/git/ref/heads/main"))
        same(before["ref"], "refs/heads/main")
        same(before["object"]["type"], "commit")
        import delivery
        if not delivery.sha(before["object"]["sha"]):
            raise ValueError
        print(json.dumps(dict(first, main_sha=before["object"]["sha"], candidate_checked=False,
                              merge_authorized=False), sort_keys=True))
        return 1 if first["reasons"] else 0
    except Exception:
        print('{"merge_authorized":false,"reasons":["unstable_or_unreadable"]}')
        return 2


if __name__ == "__main__":
    sys.exit(main())
