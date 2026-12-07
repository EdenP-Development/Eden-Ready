# ADR-001 — Android-first with portable domain
2026-12-07 | Accepted for initial engineering, not release acceptance.
## Decision
Use the pinned Eden Android starter 7325ef229eb002d0e883fd01aead3a758c24109b, native Kotlin and Jetpack Compose. Keep geometry, validation and business rules in platform-neutral Kotlin modules; isolate persistence, rendering, document output and platform integrations behind interfaces. Use versioned portable project formats; browser spike is an interoperability reference, not the shipping UI. Evaluate Compose Desktop separately before promising Windows parity. No mandatory cloud, account, WebView or external runtime service.
## Evidence
Browser and native compile/test spikes passed; integrated run https://github.com/EdenP-Development/Eden-Ready/actions/runs/47875401354 reports 2 app JUnit tests, 6 Node tests, no failures, native output accepted by browser, debug APK and lint passed. Native org.json codec is experimental, not final portable domain codec. No actual Windows runtime, native gesture, print or accessibility acceptance.
## Consequences
Start ER-03 independently of remaining UI/print research. Establish native navigation, local workspace storage and tests first. Proposed permanent package org.edenpractical.ready (must reconcile hub registry and existing packages before locking); disposable debug suffix distinct. Existing internal signing certificate retained; no persistent APK distribution until recovery and signed upgrade gate pass. Source license not selected; public visibility is not a license grant. No actual private user data in fixtures.
## Gates
Native touch and tablet/desktop usability; shared strict parser and bounded import/export; deterministic geometry and print acceptance; local storage/recovery and threat model; actual signed upgrade with retained workspace; reviewed safety content before publication. Revisit platform choice if desktop feasibility or mobile editing evidence materially contradicts assumptions.
