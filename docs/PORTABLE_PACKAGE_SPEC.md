# ER-06 — Portable preparedness package specification
Status: ER-06 A–F debug engineering milestone verified on 2026-12-15, exact revision a62fc2163bc05b469592221d2e955a3262898612, foundation run 49473906863 and runtime run 49473906841. No release authorization.

## Purpose
Export selected emergency plans with all required local dependencies, or a complete selected workspace. Recipient independently imports and reads offline; not live synchronization. Human-readable PDF is a separate export path. Preserve existing safety-related functionality free.

## Format and implementation boundaries
Use a bounded single UTF-8 container with explicit magic/version, manifest and typed length-delimited sections (encoding finalized in ER-06A). Suggested extension .edenready; do not register a MIME association until native integration. Manifest includes package UUID, format version, creation UTC timestamp, user-authored source label and revision where available, scope and section descriptors (type, version, byte length, SHA-256). No implicit device identity or telemetry. Reuse existing strict domain codecs for workspace, plan, map and location payloads. Contacts and PACE are embedded in plans. Digests detect corruption, not authenticity; initial engineering fixture is plaintext and not suitable for confidential distribution. Evaluate authenticated encryption and key/password UX before production; no custom cryptographic scheme. Unknown required section/version rejects entire package; optional extensions explicitly marked, never silently discarded on re-export. Future inventory/checklist/asset records use distinct typed sections. Keep schema independent of Android UI.

## Scope and dependency closure
- Selected plan(s): only selected workspace, requested plans and linked maps/locations; deduplicate stable IDs; never include unrelated plans, locations or contacts from other plans. Reject unresolved required links with explicit reason, preserve source records. Export preview lists included records and sensitive content; allow cancellation and scope adjustment. No silent redaction that changes plan meaning.
- Whole workspace: selected workspace and all its supported records; never include other workspaces. Selection metadata references included items only.
- No arbitrary file paths, external URL fetching, executable payloads or automatic contact/map actions. No asset/archive extraction in initial format.
- Proposed engineering bounds: at most 8 MiB encoded package, at most 1 MiB per existing record payload, at most four known sections in the implemented v1 format; enforce bytes before allocation/decoding and domain limits after decoding. Final bounds require tests; no unbounded decompression. Strict UTF-8, bounded numeric parsing, duplicate type/ID rejection, checked lengths and digest, no trailing unparsed bytes. Parse entire candidate before any writes.

## Import safety
Import preview is read-only. Verify manifest, section integrity and cross-record ownership/closure first. Report unsupported, corrupt, missing or conflicting data without modifying existing records. First supported mode: create an independent workspace copy with regenerated workspace/plan/map/location/contact IDs and consistent remapping of references and selections; never overwrite local records. Original source metadata retained separately when supported. Repeated import creates another independent copy; durable provenance and duplicate detection are not yet implemented. No implicit merge or sync. Later merge/replace modes require explicit conflict review and separate tests. User confirms import; cancellation makes no changes. Preserve existing active workspace unless explicitly selected after import.

Existing storage consists of four independently atomic records, not a cross-record transaction. Do not implement import as sequential best-effort saves. Design a durable staged transaction/journal with bounded candidate validation, original snapshots, commit/recovery protocol, readback and crash injection at each transition before enabling native import. On startup recover to entire old or entire new consistent state before response mode can read affected data. Do not overwrite unreadable originals. If safe recovery cannot be established, preserve data and report unavailable rather than pretend success. No import on session-only/unavailable records. No schema migration or change to signing keys solely for package work.

## Native export/import
Android Storage Access Framework via explicit CreateDocument/OpenDocument, no broad storage permission. Validate streamed byte count and readback where provider supports it; clearly distinguish successful write from failed/partial export. No automatic sharing, uploading, calling or navigation. Preview private addresses, contacts, notes, layouts, inventory (future) and source labels; warn copies cannot be remotely recalled. Support selective/redacted exports later with explicit dependency and content preview. No real household/business records in CI.

## Acceptance sequence
A: portable manifest/envelope and strict parser, deterministic synthetic fixtures, malformed/oversize/duplicate/unknown-version tests.
B: scope builder and dependency closure, workspace isolation and missing-reference tests.
C: candidate decode, integrity validation and remapping; source unchanged on failures.
D: durable multi-record commit/recovery proof with failure injection and cold restart.
E: native scope/privacy preview and export via picker; explicit plaintext warning for engineering builds.
F: native import preview/confirmation and independent copy, conflict/duplicate handling.
G: actual two-device synthetic export/import roundtrip, source and destination offline Quick Response, preservation of existing records, no external handler auto-launch.
H: human-readable PDF/print path, page layout/accessibility and selected content checks.
Physical device, signing/recovery and production privacy gates remain separate. No safety certification or legal compliance claims.

## Verified engineering receipt — 2026-12-15
- Exact source `a62fc2163bc05b469592221d2e955a3262898612`: foundation run 49473906863 and runtime run 49473906841 succeeded; 110 core and 43 Android tests, zero failures/errors/skips.
- Implemented format: strict UTF-8 `eden-ready-package-v1`, canonical metadata row with SHA-256, sorted known section rows with decoded byte length and SHA-256, canonical base64url payloads, mandatory END trailer with whole-envelope SHA-256. Four sections for portable workspace imports. No authenticity or confidentiality guarantee.
- Reviewed export snapshot retained defensively; actual Android CreateDocument cancellation and 1,489-byte document creation/readback verified. OpenDocument import review/cancellation and explicit independent copy verified; existing resources preserved, imported plan accessible after actual process restart. Same disposable emulator, not two devices.
- Offline response with Wi-Fi and mobile data disabled and no record changes passed. Pending journal recovery of all four records and repeat cold restart exact bytes passed. Power-loss durability on physical hardware not established.
- Plaintext sharing remains restricted to exact debug engineering application identity. Production privacy/encryption, physical two-device verification, signing/recovery, PDF/print, duplicate/provenance policy and lifecycle/concurrency hardening remain open. Do not merge or authorize production release based on this receipt alone.

## ER-06 lifecycle acceptance — 2026-12-15
Exact revision 9688cc0125bd6fa0c8a49787c4e9c9342c20280b; foundation 49647033721 and runtime 49647033665 SUCCESS: 110 core / 49 Android, zero failures/errors/skips. Ordinary write journal gate, retained export and import controllers, actual activity recreation with simulated picker/commit callbacks, explicit single-use review and stale-result rejection accepted. Real SAF export (1489 bytes), independent import, original resources preserved, offline response and four-record recovery/cold restart passed. Runtime 192 first failed on Pixel Launcher ANR, exact retry passed. Real picker/transaction recreation and independent physical devices remain unverified. Debug plaintext synthetic only; PR #9 unmerged; main ER-05. Next standalone authenticated encryption with bounded format, interoperability and negative tests, password UX and production privacy review; no signing or release changes.
