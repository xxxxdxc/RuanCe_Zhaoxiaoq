"""Shared, deterministic SM prompt and replay rules. No model or write API here."""
from datetime import datetime, timezone
from pathlib import Path
import re
import time

import windows_host
from delivery import digest, encode, text
from reader_sources import checked, decode, instant, raw, require, same

CHANNEL = "sm-local-v1"


def classify(body):
    # Positive language is deliberately closed. Never interpret an arbitrary suffix.
    require(isinstance(body, str) and 0 < len(body) <= 240 and body.isprintable())
    line = body.strip().rstrip("。！!")
    if re.fullmatch(r"(?:我已(?:经)?(?:逐项)?(?:实测|验收)[，, ]*)?(?:本次)?(?:全部|全部验收|验收|复验|所有必选项均)?通过", line):
        return "passed"
    for action, pattern in (("returned", "退回|验收不通过"), ("pending", "暂缓|待验证"),
                            ("revoked", "撤销|撤销通过|撤销验收")):
        if re.fullmatch(f"(?:{pattern})(?:[，,。:： ].+)?", line):
            return action
    raise ValueError("unclear reply")


def identity(cfg):
    d = cfg["dialogue"]
    require(d["enabled"] is True and d["person"] == "李佳雨" and d["reviewer_ref"] == cfg["reviewer_ref"]
            and d["broker_sid"] != d["reviewer_sid"]
            and all(re.fullmatch(r"S-1-5-21-(?:[0-9]+-){3}[0-9]+", d[k])
                    for k in ("broker_sid", "reviewer_sid")))
    return d


def brief(reader, probe):
    ctx, f, report = reader.ctx, reader.files, reader.report
    d = identity(reader.cfg)
    c = ctx["candidate"]
    require(ctx["stage"] == "retest" and ctx["parent"]["role"] == "qa"
            and ctx["parent"]["stage"] == "retest" and ctx["parent"]["output"]["candidate"] == c)
    if not reader.archived:
        reader.gh.review(reader.pr)
        reader.gh.ci(c, f.read("ci.json"))
    contract = f.read("contract.json")
    scope = contract["manual_scope"]
    require(contract["pbi"] == ctx["plan"]["pbi"] == report["envelope"]["requirement"]
            and scope and [i["ac"] for i in scope] == contract["required_ac"]
            and len(set(contract["required_ac"])) == len(scope)
            and all(set(i) == {"ac", "steps", "expected"} and
                    all(text(v) and v.isprintable() and len(v) <= 300 for v in i.values()) for i in scope))
    grant = f.read("dialogue.json")
    require(set(grant) == {"session", "logon", "id", "start", "end", "report_binding", "reviewer_sid"}
            and all(type(grant[k]) is int and grant[k] > 0 for k in ("session", "logon", "start", "end"))
            and re.fullmatch("[0-9a-f]{32}", grant["id"])
            and grant["reviewer_sid"] == d["reviewer_sid"]
            and grant["report_binding"] == f.read("report.json")["binding"])
    start = max(instant(report["envelope"]["receipt"]["first_action_at"]),
                instant(report["envelope"]["delivered_at"]), grant["start"])
    end = min(grant["end"], probe["expires"])
    when = instant(reader.pr["merged_at"]) if reader.archived else time.time()
    require(start <= when < end and grant["end"] - grant["start"] <= 3600)
    if not reader.archived:
        current = raw(reader.control / "dialogue-current.json")
        query = dict(stage="report", context=decode(current),
                     checks=["independent-qa", "freeze", "acceptance-host"])
        same(digest(encode(query)), grant["report_binding"])
        reader.dialogue_current = current
        reader.deadlines.append(end)
    return dict(channel=CHANNEL, reviewer_ref=d["reviewer_ref"], broker_sid=d["broker_sid"],
                grant=grant, candidate=c, scope=scope, start=start, end=end, probe=probe,
                report_sha256=digest(encode(report)), qa_ref=ctx["parent"]["evidence_ref"],
                run_sha256=f.index["files"][f"builds/{c['build_id']}/run.json"],
                contract_sha256=f.index["files"]["contract.json"], rules_sha=ctx["rules_sha"],
                start_ref=ctx["start_ref"])


def prompt(offer):
    c = offer["candidate"]
    rows = [f"Scrum Master · 李佳雨，请核对 {c['sprint']} PR #{c['pr']} 构建 {c['build_id']}",
            f"head {c['head_sha'][:10]} / base {c['base_sha'][:10]} / tested {c['tested_sha'][:10]}",
            f"产物 {c['artifact_hash'][:19]} · QA {offer['probe']['run_id']}"]
    rows += [f"{i['ac']}  {i['steps']} → {i['expected']}" for i in offer["scope"]]
    rows += ["通过表示你已亲自实测以上全部必选项且结果符合预期。可回复“验收通过”“退回，说明现象”“暂缓”或“撤销通过”。"]
    require(all(s.isprintable() for s in rows))
    return "\n".join(rows)


def journal(control, sprint, writer):
    # Reject a self-authored file even when a publisher copied its digest into the inventory.
    require(re.fullmatch("S[1-4]", sprint))
    folder = checked(Path(control) / "dialogue" / sprint, True)
    windows_host.protected(folder.parent, [])
    windows_host.protected(folder, [writer])
    paths = sorted(folder.iterdir())
    require(len(paths) <= 1000)
    events, previous, seen = [], None, set()
    for number, path in enumerate(paths, 1):
        require(path.name == f"{number:06}.json")
        windows_host.protected(checked(path), [writer], owner=writer)
        data = raw(path)
        event = decode(data)
        require(set(event) == {"offer", "peer", "at", "shown", "challenge", "body", "prompt_sha256",
                               "channel", "direction", "decision", "previous"})
        require(data == encode(event) and event["previous"] == previous
                and event["offer"]["candidate"]["sprint"] == sprint
                and re.fullmatch("[a-f0-9]{32}", event["challenge"]) and event["challenge"] not in seen
                and event["decision"] == classify(event["body"])
                and event["direction"] == "inbound" and event["channel"] == CHANNEL
                and event["prompt_sha256"] == digest(prompt(event["offer"]).encode())
                and event["offer"]["start"] <= event["shown"] <= event["at"] < event["offer"]["end"]
                and (not events or events[-1]["at"] < event["shown"]))
        same(event["peer"], peer(event["offer"]))
        transition(events, event["offer"], event["decision"])
        events.append(event)
        previous = digest(data)
        seen.add(event["challenge"])
    return folder, events, previous


def peer(offer):
    g = offer["grant"]
    return dict(sid=g["reviewer_sid"], session=g["session"], logon=g["logon"])


def transition(events, offer, decision):
    c = offer["candidate"]
    older = [e for e in events if e["offer"]["candidate"]["build_id"] == c["build_id"]]
    if older:
        require(older[-1] is events[-1] and all(e["offer"]["candidate"] == c for e in older))
        require(not any(e["decision"] == "returned" for e in older))
        require(older[-1]["decision"] != decision or older[-1]["offer"] != offer)
        if decision == "passed":
            require(not any(e["decision"] == "revoked" and e["offer"]["grant"]["id"] == offer["grant"]["id"]
                            for e in older))
    if decision == "revoked":
        require(older and older[-1]["decision"] == "passed")


def project(event, pin):
    offer = event["offer"]
    record_id = pin.removeprefix("sha256:")
    ref = "dialogue/" + record_id
    at = datetime.fromtimestamp(event["at"], timezone.utc).isoformat()
    record = dict(offer["candidate"], at=at, decision="passed", reviewer_ref=offer["reviewer_ref"],
                  record_id=record_id, defects=[],
                  checks=[dict(item, actual="本人确认全部必选项通过", evidence_ref=ref) for item in offer["scope"]])
    return dict(acceptance=record, original_acceptance_ref=ref)


def status(reader, offer):
    _, events, pin = journal(reader.control, reader.sprint, offer["broker_sid"])
    reader.dialogue_pin = pin
    if not events or events[-1]["offer"]["candidate"] != offer["candidate"]:
        return "waiting"
    last = events[-1]
    if last["decision"] == "passed" and last["offer"] != offer:
        return "stale"
    return last["decision"]


def verify(reader, probe):
    offer = brief(reader, probe)
    _, events, pin = journal(reader.control, reader.sprint, offer["broker_sid"])
    require(events and pin == reader.files.index["dialogue_sha256"])
    event = events[-1]
    same(event["offer"], offer)
    require(event["decision"] == "passed" and event["at"] <= time.time()
            and (not reader.archived or event["at"] <= instant(reader.pr["merged_at"])))
    result = project(event, pin)
    ref = result["original_acceptance_ref"]
    require(reader.ctx.get("acceptance_ref", ref) == ref)
    reader.dialogue_pin = pin
    reader.dialogue_at = event["at"]
    return result
