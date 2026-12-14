# GitHub catalog

The Android app reads this public, read-only catalog from the `main` branch.
It does not upload local edits, supplier imports, scan history, or work orders.

`manifest.json` describes device records split into JSON shards. The app uses
the first two characters of a barcode to select a shard. For example:

```json
{
  "schemaVersion": 1,
  "updatedAt": "2026-12-14T12:00:00Z",
  "deviceCount": 1,
  "shardPrefixLength": 2,
  "shards": {
    "46": "devices/46.json"
  }
}
```

`devices/46.json` is a JSON object keyed by the full barcode:

```json
{
  "4600000000000": {
    "type": "Автоматический выключатель",
    "maker": "Производитель",
    "model": "Модель",
    "nominal": "16 А",
    "details": "Описание",
    "source": "supplier_catalog"
  }
}
```

Keep shard paths relative to `catalog/`, use numeric barcode prefixes, and
update `deviceCount` and `updatedAt` when publishing catalog changes. To build
shards from a barcode-keyed JSON file, run:

```powershell
python tools/build_catalog.py path\to\devices.json
```

Review the generated records and confirm they may be published before pushing
them. Local records and supplier imports continue to work offline but remain on
that phone.

App updates are read from GitHub Releases. Publish an APK asset whose name
contains `Android` and ends in `.apk`; add `versionCode: <integer>` on its own
line in the release description. The code must be greater than the installed
app's `versionCode`.
