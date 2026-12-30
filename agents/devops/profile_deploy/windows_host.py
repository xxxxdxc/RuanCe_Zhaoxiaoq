"""Windows trust boundary. No environment-supplied identity or PID file."""
from contextlib import closing
import os
from profile_gate import identity_mode, require


def lease(path):
    import win32file
    return closing(win32file.CreateFile(str(path), win32file.GENERIC_READ, 0, None,
                                        win32file.OPEN_EXISTING, 0, None))


def sid(value):
    import win32security as security
    return security.ConvertSidToStringSid(value)


def current():
    import win32api
    import win32con
    import win32security as security
    with closing(security.OpenProcessToken(win32api.GetCurrentProcess(), win32con.TOKEN_QUERY)) as token:
        return sid(security.GetTokenInformation(token, security.TokenUser)[0])


def protected(path, writers, *, private=False, owner=None):
    """Only accept simple allow/deny ACLs on this dedicated deployment tree."""
    import win32security as security
    writers = set(writers) | {"S-1-5-18", "S-1-5-32-544"}  # SYSTEM, local admins
    descriptor = security.GetFileSecurity(str(path), security.OWNER_SECURITY_INFORMATION |
                                           security.DACL_SECURITY_INFORMATION)
    actual = sid(descriptor.GetSecurityDescriptorOwner())
    require(actual in writers and (owner is None or owner == actual), "untrusted owner")
    acl = descriptor.GetSecurityDescriptorDacl()
    require(acl is not None, "null ACL")
    for index in range(acl.GetAceCount()):
        (kind, _flags), mask, trustee = acl.GetAce(index)
        require(kind in (0, 1), "unsupported ACL")
        # generic all/write, DELETE, WRITE_DAC/OWNER, data, append, EA, delete child, attrs.
        if kind == 0 and sid(trustee) not in writers:
            require(not private and not mask & 0x500D0156, "untrusted access")


def principals(host, action):
    import win32security as security
    mode = identity_mode(host)
    ids = host["identities"]
    for value in set(ids.values()):
        account = security.ConvertStringSidToSid(value)
        require(value.startswith("S-1-5-21-") and sid(account) == value
                and security.LookupAccountSid(None, account)[2] == 1, "Windows user SID required")
    if mode == "single-user":
        require(current() == ids["publisher"], "wrong OS identity")
    elif action != "audit":
        require(current() == ids[action], "wrong OS identity")


def idle(host):
    import psutil
    import win32security as security
    users = set(host["identities"].values())
    for process in psutil.process_iter():
        try:
            if process.pid == os.getpid():
                continue
            name = process.name().lower()
            require(not name.startswith("hermes"), "Hermes running")
            if name.startswith(("python", "py.exe", "uv.exe")):
                user = sid(security.LookupAccountName(None, process.username())[0])
                require(user not in users or user == current() and
                        process.pid == os.getppid() and process.exe().lower().endswith("python.exe"),
                        "controlled Python running")
        except psutil.NoSuchProcess:
            continue  # the process exited; access denied and all other errors block


def grants(role_sid, vocabulary):
    """Resolve real local authorization group membership, including indirect groups."""
    import win32api
    import win32net
    import win32security as security
    name, domain, _ = security.LookupAccountSid(None, security.ConvertStringSidToSid(role_sid))
    require(domain.casefold() == win32api.GetComputerName().casefold(), "local role required")
    groups = win32net.NetUserGetLocalGroups(None, name)
    result = []
    for group in groups:
        if group.lower().startswith("scgrant-"):
            require(group in vocabulary, "unknown capability group")
            result.append(vocabulary[group])
        else:
            group_sid = sid(security.LookupAccountName(None, group)[0])
            require(group_sid in {"S-1-5-32-545", "S-1-5-32-555"}, "unexpected role group")
    return sorted(result)
