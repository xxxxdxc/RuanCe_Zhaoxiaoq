"""One fresh Hermes session under the observer. No query, card, or model call."""
import base64
import json
import os
from pathlib import Path
import sys


def check(condition):
    if not condition:
        raise ValueError("session could not be proven")


def sample():
    # Keep the loader's best-effort usage counters off the operator's original skills.
    root = Path(os.environ["HERMES_HOME"])
    opened = set()

    def trace(event, args):
        if event != "open" or not isinstance(args[0], str):
            return
        path = Path(args[0])
        if path == root / "SOUL.md" or path.is_relative_to(root / "skills"):
            if args[2] & (os.O_WRONLY | os.O_RDWR | os.O_CREAT | os.O_TRUNC):
                raise PermissionError("read-only observation")
            opened.add(path)

    sys.addaudithook(trace)
    from hermes_constants import get_hermes_home, get_skills_dir, profile_name_for_home
    from hermes_cli.config import load_config
    from hermes_cli.runtime_provider import resolve_runtime_with_fallback
    from hermes_cli.tools_config import _get_platform_tools
    from run_agent import AIAgent
    from tools.skills_tool import find_all_skills, skill_view

    home = get_hermes_home()
    role = profile_name_for_home(home)
    check(role and role == home.name and get_skills_dir() == home / "skills")
    config = load_config()
    model = config["model"]
    route, fallback = resolve_runtime_with_fallback(
        config, requested=model["provider"], target_model=model["default"])
    check(not fallback)
    agent = AIAgent(
        model=model["default"], provider=route["provider"], api_mode=route["api_mode"],
        base_url=route.get("base_url"), api_key=route.get("api_key"),
        enabled_toolsets=sorted(_get_platform_tools(config, "cli")),
        platform="cli", cwd=str(Path.cwd()), quiet_mode=True,
        skip_background_review=True,
    )
    try:
        tools = sorted(item["function"]["name"] for item in agent.tools)
        check(set(tools) == agent.valid_tool_names and "skill_view" in tools)
        prompt = agent._build_system_prompt()
        loaded = opened.copy()
        blocks, names, missing = agent._auto_load_skills_result
        visible = [item["name"] for item in find_all_skills()]
        check(not missing and blocks and blocks in prompt and sorted(names) == sorted(visible))
        originals = {}

        def capture(path, rendered):
            check(path in loaded)
            raw = path.read_bytes()
            text = raw.decode("utf-8").replace("\r\n", "\n").strip()
            check(text and text in rendered)
            originals[path.relative_to(home).as_posix()] = base64.b64encode(raw).decode()

        capture(home / "SOUL.md", prompt)
        for name in names:
            check(Path(name).name == name and name not in (".", ".."))
            item = json.loads(skill_view(name, task_id=agent.session_id, preprocess=False))
            folder = Path(item["skill_dir"])
            check(item["success"] and item["name"] == name and folder == home / "skills" / name)
            check(item["content"].strip() in blocks and f"[Skill directory: {folder}]" in blocks)
            capture(folder / "SKILL.md", item["content"])
        return dict(profile=role, home=str(home), workspace=str(Path.cwd()), tools=tools,
                    model=agent.model, provider=agent.provider, originals=originals,
                    session=agent.session_id, pid=os.getpid())
    finally:
        agent.close()


if __name__ == "__main__":
    # Do not forward library diagnostics or config to the parent.
    output = os.dup(1)
    with open(os.devnull, "w") as sink:
        os.dup2(sink.fileno(), 1)
        os.dup2(sink.fileno(), 2)
    sys.path.insert(0, sys.argv[1])
    result = sample()
    result["challenge"] = sys.argv[2]
    with os.fdopen(output, "wb") as stream:
        stream.write(json.dumps(result).encode())
