#!/usr/bin/env python3
"""
mixin_sig.py -- 注入形参自查。

24 小时内在形参上错两次（class_1657、AABB），两次都是凭语义直觉猜类型名。
这个脚本做两件事：
  1. target  打目标类的所有重载，把括号里那一串原样抄
  2. check   把 mixin 方法的形参表与目标方法逐项比，不靠眼睛

用法:
  python mixin_sig.py target net.minecraft.class_304 method_1435
  python mixin_sig.py check build/classes/java/main org.agmas.projektred.mixin.client.KeyMappingMixin net.minecraft.class_304 method_1435 projektred$fearBlockMove
"""
import os
import sys
import glob
import subprocess

JAVAP = r"C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot\bin\javap.exe"
MERGED = glob.glob(
    r"C:\Users\Lenovo\.gradle\caches\fabric-loom\minecraftMaven\net\minecraft"
    r"\minecraft-merged-intermediary\**\*.jar",
    recursive=True)

PRIM = {"Z": "boolean", "B": "byte", "C": "char", "S": "short",
        "I": "int", "J": "long", "F": "float", "D": "double"}


def merged_jar():
    if not MERGED:
        sys.exit("找不到 minecraft-merged-intermediary jar")
    return MERGED[0]


def javap(cp, cls):
    r = subprocess.run([JAVAP, "-p", "-cp", cp, cls], capture_output=True, timeout=180)
    txt = (r.stdout or b"").decode("utf-8", "replace")
    if not txt.strip():
        txt = (r.stderr or b"").decode("utf-8", "replace")
    return txt, r.returncode


def params_of(desc):
    body = desc[desc.index("(") + 1:desc.rindex(")")]
    out = []
    i = 0
    while i < len(body):
        c = body[i]
        if c == "L":
            j = body.index(";", i)
            out.append(body[i + 1:j].replace("/", "."))
            i = j + 1
        elif c in PRIM:
            out.append(PRIM[c])
            i += 1
        elif c == "[":
            j = i
            while body[j] == "[":
                j += 1
            if body[j] == "L":
                k = body.index(";", j)
                out.append(body[i:k + 1].replace("/", ".") + "[]")
                i = k + 1
            else:
                out.append(PRIM[body[j]] + "[]")
                i = j + 1
        else:
            i += 1
    return out


def short(types):
    return [t.rsplit(".", 1)[-1] for t in types]


def cmd_target(cls, method):
    txt, rc = javap(merged_jar(), cls)
    if rc != 0:
        print(txt[:500])
        sys.exit(rc)
    hits = [l.strip() for l in txt.splitlines() if (" " + method + "(") in l]
    if not hits:
        print("没找到 %s.%s，方法表：" % (cls, method))
        for l in txt.splitlines():
            if "(" in l and l.strip().startswith(("public", "protected", "private")):
                print("   ", l.strip())
        sys.exit(1)
    for h in hits:
        print(h)
        print("    参数:", h[h.index("(") + 1:h.index(")")])


def cmd_check(cp, mixin_cls, target_cls, target_method, mixin_method):
    target_txt, rc = javap(merged_jar(), target_cls)
    if rc != 0:
        print(target_txt[:500])
        sys.exit(rc)
    overloads = [l.strip() for l in target_txt.splitlines() if (" " + target_method + "(") in l]
    if not overloads:
        sys.exit("目标类里没有 %s" % target_method)

    mixin_txt, rc = javap(cp, mixin_cls)
    if rc != 0:
        print(mixin_txt[:500])
        sys.exit(rc)
    line = None
    for l in mixin_txt.splitlines():
        if (" " + mixin_method + "(") in l:
            line = l.strip()
            break
    if line is None:
        print("mixin 里没找到 %s，方法表：" % mixin_method)
        for l in mixin_txt.splitlines():
            if "(" in l:
                print("   ", l.strip())
        sys.exit(1)

    desc = line[line.rindex("("):line.rindex(")") + 1]
    mixin_params = params_of(desc)
    if not mixin_params:
        sys.exit("mixin 方法没有形参")
    callback = mixin_params[-1]
    if not callback.startswith("CallbackInfo"):
        sys.exit("最后一个形参是 %s，不是 CallbackInfo*，参数顺序有问题" % callback)
    mine = mixin_params[:-1]
    print("mixin 形参:", short(mine))
    print("回调:", callback)

    for ov in overloads:
        tgt = params_of(ov[ov.rindex("("):ov.rindex(")") + 1])
        print("--- 目标重载:", short(tgt))
        if short(tgt) == short(mine):
            print("    MATCH")
            return True
        n = min(len(tgt), len(mine))
        for i in range(n):
            if tgt[i].rsplit(".", 1)[-1] != mine[i].rsplit(".", 1)[-1]:
                print("    第 %d 个不同: 目标 %s / 我写 %s" % (
                    i + 1, tgt[i].rsplit(".", 1)[-1], mine[i].rsplit(".", 1)[-1]))
                break
        if len(tgt) != len(mine):
            print("    参数量不同: 目标 %d / 我写 %d" % (len(tgt), len(mine)))
    print("都不匹配")
    return False


if __name__ == "__main__":
    if len(sys.argv) < 4:
        print(__doc__)
        sys.exit(2)
    mode = sys.argv[1]
    if mode == "target":
        cmd_target(sys.argv[2], sys.argv[3])
    elif mode == "check":
        if len(sys.argv) < 7:
            print(__doc__)
            sys.exit(2)
        ok = cmd_check(*sys.argv[2:7])
        sys.exit(0 if ok else 1)
    else:
        print(__doc__)
        sys.exit(2)
