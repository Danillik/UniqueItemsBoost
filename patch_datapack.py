#!/usr/bin/env python3
"""Делает из UniqueItems.zip оптимизированную версию под мод UniqueItems Boost.
Использование: python3 patch_datapack.py UniqueItems.zip UniqueItems-Optimized.zip
"""
import re, sys, zipfile

SRC, DST = sys.argv[1], sys.argv[2]
FN = "data/uniqueitems/function/"
SCOPE = {"weapon.*": "w", "weapon.mainhand": "m", "weapon.offhand": "o",
         "hotbar.*": "b", "container.*": "c"}

ITEMS = re.compile(
    r'items entity @s (weapon\.\*|weapon\.mainhand|weapon\.offhand|hotbar\.\*|container\.\*) '
    r'\*\[custom_data~\{unique_items:\{sphere:\\?"(\w+)\\?"\}\}\]')
AS_ALL_SEL = re.compile(r'\bas @a\[')
AS_ALL = re.compile(r'\bas @a(?=\s)')

stats = {"items": 0, "as": 0}

def transform(text):
    out = []
    for line in text.split("\n"):
        if line.startswith("#") or not line.strip():
            out.append(line); continue
        def rep(m):
            stats["items"] += 1
            return f"entity @s[tag=uim.{SCOPE[m.group(1)]}.{m.group(2)}]"
        line = ITEMS.sub(rep, line)
        n1 = len(AS_ALL_SEL.findall(line)); n2 = len(AS_ALL.findall(line))
        stats["as"] += n1 + n2
        line = AS_ALL_SEL.sub("as @a[tag=uim.active,", line)
        line = AS_ALL.sub("as @a[tag=uim.active]", line)
        out.append(line)
    return "\n".join(out)

zin = zipfile.ZipFile(SRC)
zout = zipfile.ZipFile(DST, "w", zipfile.ZIP_DEFLATED)
for info in zin.infolist():
    data = zin.read(info.filename)
    name = info.filename
    if name in (FN + "tick.mcfunction", FN + "fast_tick.mcfunction"):
        base = name[len(FN):-len(".mcfunction")]          # tick / fast_tick
        flag = "#uim_t" if base == "tick" else "#uim_f"
        text = data.decode("utf-8")
        zout.writestr(f"{FN}vanilla/{base}.mcfunction", text)            # оригинал (запасной путь)
        opt = transform(text).rstrip("\n") + f"\nscoreboard players set {flag} uniqueitems.tmp 0\n"
        zout.writestr(f"{FN}opt/{base}.mcfunction", opt)                 # оптимизированный путь
        stub = (f"# Мод UniqueItems Boost ставит {flag}=1 каждый тик. Нет мода - работает оригинальная логика.\n"
                f"execute if score {flag} uniqueitems.tmp matches 1 run return run function uniqueitems:opt/{base}\n"
                f"function uniqueitems:vanilla/{base}\n")
        zout.writestr(name, stub)
    elif name == "pack.mcmeta":
        zout.writestr(name, data.decode("utf-8").replace("UniqueItems — сферы", "UniqueItems — сферы (Boost)"))
    else:
        zout.writestr(info, data)
zout.close()
print(f"заменено проверок items entity: {stats['items']}, ограничено 'as @a': {stats['as']}")
