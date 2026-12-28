"""Read-only main guard inventory. Public mode never loads the SM config or a token."""
import json
from pathlib import Path
import sys

if __name__ == "__main__":
    sys.path[:0] = [str(Path(__file__).resolve().parent), str(Path(__file__).resolve().parents[1] / "s1"),
                    str(Path(__file__).resolve().parents[3] / "script/governance")]

from reader_sources import REPO, ResponseError, request, same
from delivery import digest, encode

RULESET = 30403140
VERSION = "2026-12-28T07:07:58.416Z"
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


def inspect(get, registered):
    """Keep the observed rules distinct from #16's independent authorization boundary."""
    reasons = []
    facts = dict(repository=REPO, branch="main", reasons=reasons)
    readings = {}

    def read(path, label):
        try:
            value = get(path)
            readings[label] = value
            facts[label + "_http"] = 200
            return value
        except ResponseError as error:
            facts[label + "_http"] = error.status
            if label != "classic" or error.status != 404:
                reasons.append(label + "_unreadable")
            return None

    rows = read(RULES, "effective")
    classic = read(CLASSIC, "classic")
    if classic is None:
        reasons.append("classic_writer_restriction_unverified")
    if rows == []:
        if classic is None:
            reasons.append("no_verified_main_protection")
        facts["mode"] = "classic" if classic is not None else "unverified"
    elif not isinstance(rows, list):
        facts["mode"] = "unverified"
        reasons.append("effective_rules_unverified")
    else:
        facts["mode"] = "ruleset"
        # Never follow URLs or arbitrary IDs from a response.
        detail = read(DETAIL, "detail")
        if isinstance(detail, dict):
            try:
                check_ruleset(rows, detail, registered, facts)
            except (KeyError, TypeError, ValueError, AttributeError):
                reasons.append("malformed_ruleset")
        else:
            reasons.append("missing_ruleset_detail")
        # Even a fully verified set of PR constraints cannot grant exclusive main write access.
        reasons.append("service_16_rejects_active_rulesets")
    facts["snapshot_sha256"] = digest(encode(readings))
    return facts, classic


def check_ruleset(rows, detail, registered, facts):
    errors = facts["reasons"]
    facts["ruleset_id"] = RULESET
    facts["effective_types"] = sorted(r["type"] for r in rows if r.get("type") in {
        "deletion", "non_fast_forward", "pull_request", "required_status_checks"})
    if (not equal(detail["id"], RULESET) or detail["source_type"] != "Repository"
            or detail["source"] != REPO or detail["target"] != "branch" or detail["enforcement"] != "active"
            or not equal(detail["conditions"], {"ref_name": {"include": ["refs/heads/main"], "exclude": []}})
            or not all(r["ruleset_source_type"] == "Repository" and r["ruleset_source"] == REPO
                       and equal(r["ruleset_id"], RULESET) for r in rows)):
        errors.append("wrong_scope_or_source")
    else:
        facts["source_verified"] = True
    if detail["updated_at"] != VERSION:
        errors.append("unapproved_ruleset_revision")
    else:
        facts["updated_at"] = VERSION
    if "bypass_actors" not in detail:
        errors.append("bypass_actors_not_visible")
    elif not equal(detail["bypass_actors"], []):
        errors.append("bypass_not_empty")
    if not any(r["type"] == "update" for r in rows):
        errors.append("ruleset_has_no_exclusive_update_restriction")

    def by_type(items):
        return {r["type"]: r.get("parameters") for r in items}

    effective, rules = by_type(rows), by_type(detail["rules"])
    expected = {"deletion", "non_fast_forward", "pull_request", "required_status_checks"}
    if (set(effective) != expected or len(rows) != len(detail["rules"]) or len(rows) != len(expected)
            or not equal(effective, rules)):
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
    if (checks["strict_required_status_checks_policy"] is not True or checks["do_not_enforce_on_create"] is not False
            or len(entries) != len(required) or not equal(required, approved)):
        errors.append("required_checks_changed")
    else:
        facts["strict_checks"] = required
    if not equal(registered, required):
        errors.append("runner_registry_mismatch")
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
