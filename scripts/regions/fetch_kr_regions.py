import csv
import json
import os
import time
import urllib.parse
import urllib.request
from pathlib import Path

API_URL = (
    "https://apis.data.go.kr/1741000/"
    "StanReginCd/getStanReginCdList"
)

ROOT = Path(__file__).resolve().parents[2]

OUTPUT = ROOT / "src/main/resources/data/regions/KR.csv"

PAGE_SIZE = 1000

KEY = urllib.parse.unquote(
    os.environ.get("DATA_GO_KR_KEY", "")
).strip()

if not KEY:
    raise SystemExit("DATA_GO_KR_KEY is missing")


def fetch_page(page):

    params = urllib.parse.urlencode({
        "ServiceKey": KEY,
        "pageNo": page,
        "numOfRows": PAGE_SIZE,
        "type": "json",
        "flag": "Y"
    })

    try:
        with urllib.request.urlopen(
            f"{API_URL}?{params}",
            timeout=30
        ) as response:

            data = json.load(response)

    except Exception as error:
        raise SystemExit(
            f"API request failed: {type(error).__name__}"
        ) from None

    if "StanReginCd" not in data:
        raise RuntimeError(
            "Unexpected API response: " + str(data)
        )

    blocks = data["StanReginCd"]

    head = {}

    for block in blocks:
        for item in block.get("head", []):
            head.update(item)

    result = head.get("RESULT", {})

    if result.get("resultCode") != "INFO-0":
        raise RuntimeError(result)

    rows = []

    for block in blocks:
        rows.extend(block.get("row", []))

    return int(head["totalCount"]), rows


all_rows = []
page = 1
total = None

while total is None or len(all_rows) < total:

    count, rows = fetch_page(page)

    if total is None:
        total = count
    elif total != count:
        raise RuntimeError("Total count changed")

    if not rows:
        raise RuntimeError("Unexpected empty page")

    all_rows.extend(rows)

    print(
        f"Page {page}: "
        f"{len(all_rows):,}/{total:,}"
    )

    page += 1

    time.sleep(0.2)


codes = [row["region_cd"] for row in all_rows]

assert len(all_rows) == total
assert len(codes) == len(set(codes)), "Duplicate codes"

region_codes_by_name = {
    " ".join(row["locatadd_nm"].split()): row["region_cd"]
    for row in all_rows
    if str(row["umd_cd"]) == "000"
    and str(row["ri_cd"]) == "00"
}

regions = {}

for row in all_rows:

    if str(row["umd_cd"]) != "000":
        continue

    if str(row["ri_cd"]) != "00":
        continue

    code = row["region_cd"]

    full_name = " ".join(row["locatadd_nm"].split())

    parent_name = full_name.rpartition(" ")[0]

    parent = region_codes_by_name.get(
        parent_name,
        row["locathigh_cd"]
    )

    if parent == "0000000000":
        parent = ""

    if parent != row["locathigh_cd"] and parent:
        print(f"Corrected parent: {full_name} -> {parent}")

    regions[code] = {
        "code": code,
        "parent_code": parent,
        "name": row["locallow_nm"],
        "name_en": "",
        "selectable": "true",
        "display_order": int(row["locat_order"])
    }


ordered = []
pending = dict(regions)
completed = set()

while pending:

    ready = [
        row for row in pending.values()
        if not row["parent_code"]
        or row["parent_code"] in completed
    ]

    if not ready:
        raise RuntimeError(
            f"Unresolved parent regions: {pending}"
        )

    ready.sort(
        key=lambda row: (
            row["parent_code"],
            row["display_order"],
            row["code"]
        )
    )

    for row in ready:
        ordered.append(row)
        completed.add(row["code"])
        del pending[row["code"]]


# Apply English names and normalize sibling order.

mapping_file = ROOT / "scripts/regions/KR_names_en.csv"

with mapping_file.open(encoding="utf-8") as file:
    english_names = {
        row["code"]: row["name_en"]
        for row in csv.DictReader(file)
    }

missing = []

for row in ordered:

    row["name_en"] = english_names.get(row["code"], "")

    if not row["name_en"]:
        missing.append(row["code"])

    parent = regions.get(row["parent_code"])

    if parent:
        prefix = parent["name"] + " "

        if row["name"].startswith(prefix):
            row["name"] = row["name"][len(prefix):]

if missing:
    raise RuntimeError(
        f"Missing English names: {missing}"
    )

groups = {}

for row in ordered:
    groups.setdefault(row["parent_code"], []).append(row)

for siblings in groups.values():

    siblings.sort(
        key=lambda row: (row["name"], row["code"])
    )

    for index, row in enumerate(siblings):
        row["display_order"] = index

ordered = []
queue = [""]

while queue:

    parent_code = queue.pop(0)

    for row in groups.get(parent_code, []):
        ordered.append(row)
        queue.append(row["code"])


OUTPUT.parent.mkdir(parents=True, exist_ok=True)

with OUTPUT.open(
    "w",
    encoding="utf-8",
    newline=""
) as file:

    writer = csv.DictWriter(
        file,
        fieldnames=[
            "code",
            "parent_code",
            "name",
            "name_en",
            "selectable",
            "display_order"
        ]
    )

    writer.writeheader()
    writer.writerows(ordered)


print()
print(f"Total API records: {len(all_rows):,}")
print(f"Selected regions: {len(ordered):,}")
print(f"Root regions: {sum(not r['parent_code'] for r in ordered)}")
print(f"Saved: {OUTPUT}")
