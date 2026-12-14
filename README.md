# Utilities Electrician

Android utility app for meter checks, barcode lookup, offline product records,
work orders, OCR, and an offline Mariupol map and route planner.

## Catalog and synchronization

The app has no sync-server. It reads a public, read-only product catalog from
`catalog/` on the `main` branch. Lookups download only the shard for the first
two barcode characters. The app caches downloaded shards and keeps manual
records, supplier imports, scan history, unresolved codes, and work orders on
the device. Those local changes are not uploaded or shared between phones.

The catalog is intentionally empty in this commit. Its format and a converter
for a barcode-keyed JSON file are documented in [catalog/README.md](catalog/README.md).
Review generated data before pushing it to the public repository.

## App updates

The app checks public GitHub Releases. To publish an update, attach an APK asset
whose filename contains `Android` and ends in `.apk`, and include a line such
as `versionCode: 51` in the release description. The version code must be higher
than the installed app's version code. Android verifies the APK signing key
before installing it.

The routing graph and address index are generated from OpenStreetMap data with
`build_route_graph.py`; the app bundles the resulting offline assets.
