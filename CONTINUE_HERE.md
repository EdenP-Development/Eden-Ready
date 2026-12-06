# Eden Ready — current handoff
2026-12-06 | ER-01 documentation initialization.
Public organization repository verified; concept documents transferred from hub PR #3. No executable application, CI, signing, billing or release yet. Read docs/CONOPS.md, DESIGN_BIBLE.md, DEVELOPMENT_BIBLE.md, ROADMAP.md and current [hub](https://github.com/EdenP-Development/Eden-Development-Standards). Next: ER-02 map editor technical spike and platform decision, then initialize appropriate pinned starter and establish CI. Android-first is provisional; desktop map editing is a material requirement. Use synthetic layouts only. No real plans, private records or credentials in Git. Source license and package identity pending; public visibility is owner-approved. Keep this handoff authoritative and hub updated for material milestones. Regular ChatGPT/GitHub first; Work for substantial engineering; Codex last resort with explicit approval.

## Mandatory signing gate — owner reminder 2026-12-06
Track [ER-SIGN-01](https://github.com/EdenP-Development/Eden-Ready/issues/2). Plan identity alongside ER-02/03; complete dedicated internal signer, two independently recoverable encrypted backups, two scoped organization Actions secrets, trusted signing preflight and signed upgrade proof before any persistent APK distribution. Disposable CI only until gate passes. No keys or secrets configured yet; production channel separate. Never rotate existing keys or change package ID for convenience.

## Research-intensive development — owner direction 2026-12-06
Read [research library](research/README.md) and [agenda](research/RESEARCH_INDEX.md). RES-01/02 start alongside ER-02; research is continuous, feature-led and source-traceable. Candidate sources are not approved content. No safety content promoted yet.

## Evergreen maintenance — owner direction
Follow [evergreen content policy](docs/EVERGREEN_CONTENT_POLICY.md): research-heavy development, durable local tools, dated source references and user-confirmed applicability; no live regulatory service or fixed weekly/monthly update commitment. Promptly address material safety defects. No architecture or signing gate changes.

## Personalized workspace and jurisdiction scope — owner direction
Manual, editable workspace preferences and date-based schedules/views; complete free searchable knowledge library independent of workspace filters. Federal/selected state focus; note local variation and direct users to relevant local authorities, allow custom local references, no exhaustive county coverage or automatic applicability claims. See Design Bible and Evergreen Content Policy. No implementation yet.

## Workspace labels — owner decision
Use Residence, Business, Property, Other as the four generalized setup options. Editable, non-restrictive categories; optional subtypes later. See Design Bible. No implementation yet.

## Competitive research checkpoint
Initial RES-14 desk study: [competitive landscape](research/briefs/RES-14-2026-12-06-COMPETITIVE-LANDSCAPE.md). Household, mapping, safety and business planning competitors identified; no hands-on tests or unique-market claims. ER-02 and ER-SIGN-01 remain next technical priorities; org secrets unconfigured in recorded evidence.

## Shared troubleshooting and lessons learned — portfolio operating practice
Search the [hub lessons library](https://github.com/EdenP-Development/Eden-Development-Standards/blob/main/LESSONS_LEARNED.md) before material investigations. Record reusable issues, meaningful failed approaches, verified fixes and workarounds centrally as they occur or at normal milestones; link exact evidence, distinguish hypotheses from proven resolutions, sanitize public records and keep private data out of Git. If hub access is blocked, note pending synchronization here. Research and safety-content evidence stays in the existing source register and research library; do not turn unverified troubleshooting into safety guidance. No duplicate reporting or additional release gate.

## ER-SIGN-01 signing generation checkpoint — 2026-12-06
Owner explicitly prefers assistant-generated signing values and direct organization secret entry rather than local PC scripting. Assistant generated a dedicated RSA-3072 PKCS12 internal signer in session execution environment; a synthetic JAR signature verified and Base64 decoded to identical keystore bytes. Public certificate SHA-256: `0634d8b9eed5686c8a632d4ae59795629f5519a273762b06dce33bbb8dd28b2f`. Secret names EDEN_READY_INTERNAL_KEYSTORE_BASE64 and EDEN_READY_INTERNAL_KEYSTORE_PASSWORD. Private recovery bundle delivered to owner through chat, not Git; bundle includes plaintext credentials and must be protected. This is an owner-directed deviation from local generation preference; independent encrypted recovery and custody are not verified. Do not regenerate or rotate this signer. Owner must add both secrets scoped to Eden-Ready and preserve recovery copies; no secret values in source, issues, logs or handoffs. Package ID, secret scope, trusted Android signing preflight, APK identity and two-build upgrade proof remain pending. No persistent APK distribution until gate passes. For future signing setup favor minimal owner steps while preserving mandatory safeguards; never require PC scripts merely for convenience of assistant.

## ER-SIGN-01 owner configuration checkpoint
Owner confirms both organization secrets created. Exact selected-repository scope and secret access not independently verified. Trusted-main-only workflow `.github/workflows/signing-preflight.yml` committed at c74ef58f5af974e3afb08d6ba47d922c48f864d4; checks original pinned certificate and synthetic JAR signing without publishing artifacts. Initial push-run lookup returned no runs; verification pending. If needed dispatch workflow on main. Do not regenerate the signer. Owner recovery copies, permanent package ID and signed APK upgrade proof remain pending; no persistent APK distribution yet.

## Signing preflight evidence — PASS
GitHub Actions [run 47693795572](https://github.com/EdenP-Development/Eden-Ready/actions/runs/47693795572), job 146222049861, completed successfully; certificate/private-key verification step passed at workflow commit c74ef58f5af974e3afb08d6ba47d922c48f864d4. Both secrets accessible to Eden-Ready and match pinned original certificate. Exclusive selected-repository access not independently inspected. Owner recovery backups, package identity, trusted APK signing and signed upgrade/data-preservation proof remain pending. No APK distributed.
