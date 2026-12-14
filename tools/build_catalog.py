#!/usr/bin/env python3
"""Split a barcode-keyed JSON database into read-only GitHub catalog shards."""

import argparse
import json
import re
from datetime import datetime, timezone
from pathlib import Path


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="input JSON object keyed by barcode")
    parser.add_argument("--output", type=Path, default=Path("catalog"), help="catalog directory")
    parser.add_argument("--prefix-length", type=int, default=2, choices=range(1, 5))
    args = parser.parse_args()

    with args.source.open("r", encoding="utf-8") as source_file:
        records = json.load(source_file)
    if not isinstance(records, dict):
        raise SystemExit("Source JSON must be an object keyed by barcode")

    shards: dict[str, dict[str, dict]] = {}
    for barcode, record in records.items():
        if not isinstance(barcode, str) or not re.fullmatch(r"[A-Za-z0-9_-]+", barcode):
            raise SystemExit(f"Invalid barcode key: {barcode!r}")
        if len(barcode) < args.prefix_length or not isinstance(record, dict):
            raise SystemExit(f"Invalid record for barcode: {barcode}")
        prefix = barcode[: args.prefix_length]
        shards.setdefault(prefix, {})[barcode] = record

    output = args.output.resolve()
    devices_dir = output / "devices"
    devices_dir.mkdir(parents=True, exist_ok=True)
    shard_map = {}
    for prefix, shard in sorted(shards.items()):
        relative = f"devices/{prefix}.json"
        temp = devices_dir / f"{prefix}.json.tmp"
        target = devices_dir / f"{prefix}.json"
        temp.write_text(json.dumps(shard, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
        temp.replace(target)
        shard_map[prefix] = relative

    manifest = {
        "schemaVersion": 1,
        "updatedAt": datetime.now(timezone.utc).isoformat().replace("+00:00", "Z"),
        "deviceCount": len(records),
        "shardPrefixLength": args.prefix_length,
        "shards": shard_map,
    }
    manifest_temp = output / "manifest.json.tmp"
    manifest_temp.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    manifest_temp.replace(output / "manifest.json")
    print(f"Wrote {len(records)} records to {len(shards)} catalog shards in {output}")


if __name__ == "__main__":
    main()
