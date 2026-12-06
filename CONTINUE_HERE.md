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

## ER-02 implementation checkpoint
Experimental browser comparison fixture in spikes/map-studio: bounded versioned geometry, coordinate editing, marker/route rendering, undo, zoom, JSON export/import and browser print. Five model tests configured in secret-free Node 22 Actions workflow; results not yet verified. Native Compose comparison, touch/desktop interaction, print inspection and final platform decision remain pending. No production storage or certified route validation. Signing issue #2 remains mandatory; no secrets configured. Next inspect CI and fix failures, then compare native approach and finalize package identity.
