# Component Audit: scope and technical workflow (add-on 2, AEMaaCS only)

Status: **DRAFT v4 for discussion**, 2026-11-27. Replaces the parked "Content Analysis" placeholder (ARCHITECTURE.md
sections 2 and 5.4) once confirmed. Where this file and ARCHITECTURE.md disagree, this file wins.

Owner requirements (2026-11-26 / 27):
1. **Two analyses per run**: a **Technical Audit** (developers, architects) and a **Business Summary** (account managers,
   project managers, business owners: metrics).
2. **Nothing real-time.** All processing in AEM back-end features (Sling Jobs, scheduled jobs, Inbox notifications).
3. **No impact on the instance**; built once for every DEPT client.
4. **Run cap per environment in OSGi config, enforced in the back end** (Stage 5 per day, Production 1 per 3 days).
5. **Admin console**: every field self-explanatory, same layout as the Component Library Setup console, every validation
   handled in the console, no functional error ever shown.
6. **Housekeeping job** for every node the add-on stores, so the repository stays healthy.
7. **VERY STRICT: every query backed by an index, and no processing of any kind on Publish.**

## 1. Name and platform

- **Component Audit** (console tile *Component Audit*; Java package `com.dept.addons.core.audit`; job topics
  `dept/addons/audit/*`).
- **AEMaaCS only**, on branch `feature/component-audit` in `dept-addons-aemaacs`. `main` of both repositories is
  untouched; nothing is merged into or verified on 6.5 until the owner decides.

## 2. The two reports

| | Technical Audit | Business Summary |
| --- | --- | --- |
| Readers | Developers, architects, tech leads | Account managers, project managers, business owners |
| Language | AEM terms: resource types, paths, classifications | Plain words; no paths or resource types |
| Content | Section 3 | Section 4 |
| File | `Technical-Audit-<project>-<yyyy-mm-dd>.xlsx` (CSV + Markdown zip if POI cannot load) | `Business-Summary-<project>-<yyyy-mm-dd>.xlsx` + the same view in the console |
| Notified group | `dept-addons-audit-tech` | `dept-addons-audit-business` |
| Source | `analysis.json.gz` of the run | `summary.json` of the run (same analysis, so the numbers always agree) |

## 3. Technical Audit

Ported 1:1 from context.md Part 3; the extension's engine is the oracle (context.md Part 7): same content, same numbers.

| Area | Detail |
| --- | --- |
| Component inventory | Every component, group, title, path, dialog type (Touch UI, classic, inherited, none), HTL/JSP, quality score |
| Classification | `ootb`, `proxied`, `proxied-customized`, `custom`; super-type chain (max 10, cycle-safe); overlays; Core Components version hint; legacy foundation |
| Usage | Per component: instances, pages, templates (structure / initial), XF variants; used / via proxies / unused; Heavy / Moderate / Light |
| Component-Page map | Every page, template and fragment each component is on |
| Pages | Template, components, fragments, unresolved components; **new from AEM:** published, last modified, live copy, language |
| Templates | Editable and static, status, policies, allowed components, pages per template, unused, draft/disabled with pages, pages with no template |
| Experience Fragments | Fragments, variants, where used, unused |
| Unresolved references | Resource types and templates used by content but defined nowhere; legacy components in content |
| Duplicates, cross-site reuse | **Kept** (owner, 2026-11-27; section 5.1) |
| Recommendations | **No sheet**; one fixed action sentence per metric in the Business Summary (owner, 2026-11-27; section 5.2) |

## 4. Business Summary

**4.1 Metrics matrix** (one row per metric): Area · Metric · Value (count and %) · Status (Green / Amber / Red) ·
Benchmark · Trend vs previous run · Business impact · Action · Effort (S / M / L). "Action" and "Effort" are fixed text
per metric (section 5.2).

| Area | Metrics | Default Amber / Red |
| --- | --- | --- |
| Component health | Total components; custom vs proxy vs OOTB share; average quality score; no dialog; no group | quality < 80 / < 60 |
| Usage | Unused custom components; components on < 3 pages; top 10 most used | unused > 10% / > 25% |
| Duplication | Exact duplicate pairs; near duplicates ≥ 80%; same component in several sites | > 0 / > 5 exact |
| Templates | Templates; unused; static in use; pages without a template | static in use > 0 = Red |
| Experience Fragments | Fragments; unused | > 20% / > 40% |
| Cloud readiness | JSP components; classic dialogs; /libs overlays; deprecated foundation; old Core versions | any > 0 = Red (old Core = Amber) |
| Content risk | Unresolved resource types; missing templates; disabled templates with pages | any > 0 = Red |
| Governance | Unused components still allowed by policies; inheritance deeper than 3 | > 0 = Amber |

**4.2 Site matrix**: rows = sites, columns = headline metrics. **4.3 Health score**: 0-100 per area and overall.
Benchmarks are defaults, editable per client in the console.

## 5. Duplicates and recommendations (decided 2026-11-27)

Owner decisions: **duplicate detection and cross-site reuse are kept**; **the Recommendations sheet is dropped**, and
each Business Summary metric carries one fixed action sentence. The logic is recorded below for reference.

### 5.1 Duplicate detection (and cross-site reuse)

**Logic (extension, `src/audit/duplicateDetector.ts`, context.md Part 3 section 6.2):**
1. For each component, list its files (`.content.xml`, `.html`, `.jsp`, `.js`, `.css`, `.less`, `.scss`, `.json`), the
   whole folder including dialogs and clientlibs.
2. Normalise each file (line endings; in `.content.xml` drop titles, descriptions, group, super type, icon, dates, users,
   namespaces) and take a SHA-256 fingerprint.
3. Candidate pairs only, not every pair: components with the same folder name, or with an identical HTL/JSP script
   (groups larger than 25 ignored). A component and its own versioned child are never paired.
4. Similarity = files with the same fingerprint / all files of the pair. 100% = exact, ≥ threshold (50) = near;
   same-site or cross-site. The copy to keep is the one used more.
5. Cross-site reuse: components with the same name in several sites, and the share of identical files.

**Cost:** reads only `/apps/<project>/components` (on Cloud Service `/apps` is part of the deployed code image, not the
content store) and never reads content. For a project of about 50 components that is a few hundred small files: a
fraction of a second of hashing. Pair comparison is bounded by step 3. **No measurable load; the content walk is where the
cost is.**

**Value:** it is the only source of the consolidation numbers (the most direct cost saving for a client) and of the
Duplication row of the Business Summary.

**Recommendation: keep it.** If dropped: no Duplicate Analysis or Cross-Site Reuse sheets, no Duplication area in the
summary, and the "file fingerprint" read in stage 2 goes away.

### 5.2 Recommendations

**Logic (extension, `generateRecommendations`, context.md Part 3 section 6.3):** 24 fixed rules. Each is a filter over
data the analysis already has (for example "classification is custom AND usage is unused"); when the filter matches at
least one item it emits one row: category, impact (high / medium / low), finding with the count, a fixed recommendation
text, and the affected items. No repository read, no learning, no weighting: a static rule table.

**Cost:** none worth measuring (in-memory filters over the analysis).

**Recommendation: drop the Recommendations sheet** (it repeats generic advice, as you say), **but keep one fixed "Action"
sentence per metric in the Business Summary**, because account and project managers need to know what a Red means.
That sentence lives in the metric definition; there is no rule engine. Rule 22 (Sling Model) is gone either way.

## 6. End-to-end technical workflow

### 6.1 Rules that hold at every step

- **Request threads never analyse.** A request may only validate and enqueue a job, read a stored run record, or stream
  a stored file.
- **Author only** (section 9). Service user reads `/apps`, `/conf`, `/content`; writes only `/var/dept-addons/audit`.
- **Each stage is its own job topic** in one queue; it reads the previous stage's stored output, writes its own and
  enqueues the next. A failure or a pod restart retries only that stage. Every stage is idempotent.
- **Every stage checks** the kill switch and `JobExecutionContext.isStopped()` between batches.
- **Every query uses an index**, enforced with `OPTION(TRAVERSAL FAIL)` (section 9).

### 6.2 Sequence

```mermaid
sequenceDiagram
    autonumber
    actor Admin as Audit admin (console)
    participant Servlet as Audit API servlet (Author)
    participant Sched as Sling scheduled job (cron)
    participant Queue as Sling Job queue "dept-addons-audit"<br/>ordered, 1 thread, MIN priority
    participant Jobs as Stage jobs (JobExecutor)
    participant Repo as Oak repository (read-only)
    participant Var as /var/dept-addons/audit
    participant Inbox as AEM Inbox (TaskManager)
    actor Biz as Account / PM / business
    actor Tech as Developers / architects

    Admin->>Servlet: POST run (project, options)
    Sched-->>Queue: or: scheduled run in the off-peak window
    Servlet->>Servlet: validate (same validator as the console), permission, kill switch
    Servlet->>Var: run-cap pre-check (read quota ledger)
    alt cap reached
        Servlet-->>Admin: 429, "next run allowed at ..." (nothing queued)
    end
    Servlet->>Var: create run record (QUEUED)
    Servlet->>Queue: add job audit/prepare
    Servlet-->>Admin: 202 Accepted, runId (no waiting)

    Queue->>Jobs: 1. prepare
    Jobs->>Var: AUTHORITATIVE run-cap check + quota ledger entry (one atomic save)
    alt cap reached or lock held
        Jobs->>Var: status REJECTED
        Jobs->>Inbox: Notification to requester: rejected, next allowed time
    end
    Jobs->>Var: take lock, freeze settings + benchmarks, status RUNNING
    Jobs->>Queue: add audit/components

    Queue->>Jobs: 2. components
    Jobs->>Repo: read /apps/<project>/components (ComponentManager, cq:dialog, files)
    Jobs->>Var: stage/components.json.gz
    Jobs->>Queue: add audit/content

    Queue->>Jobs: 3. content (throttled, index-driven)
    Jobs->>Repo: facet query: every sling:resourceType used under each site root + counts (custom index)
    loop each resource type, each site partition
        Jobs->>Jobs: rate limit + JVM load/heap back-off, stop check
        Jobs->>Repo: sling:resourceType = $rt query (custom index), OPTION(TRAVERSAL FAIL)
        Jobs->>Var: append stage/usage.ndjson.gz, checkpoint
    end
    Jobs->>Repo: cq:template and fragmentVariationPath queries (custom index)
    Jobs->>Repo: page list (OOTB cqPageLucene) + page properties (jcr:content node only) + /conf templates
    Jobs->>Var: stage/pages.ndjson.gz
    Jobs->>Queue: add audit/analyse


    Queue->>Jobs: 5. analyse (no repository read)
    Jobs->>Var: analysis.json.gz + summary.json

    Queue->>Jobs: 6. report (no repository read)
    Jobs->>Var: Technical-Audit.xlsx + Business-Summary.xlsx (POI streaming)

    Queue->>Jobs: 7. finalise
    Jobs->>Var: status SUCCEEDED, delete stage files, release lock
    Jobs->>Inbox: Notification to requester + business group, and to tech group (task ids stored on the run)

    Biz->>Servlet: console run page / download summary (stored file)
    Tech->>Servlet: download technical report (stored file)

    Note over Sched,Var: Daily: audit/housekeeping on the same queue (section 8)
```

### 6.3 Steps in detail

| # | Step (job topic) | Reads | Writes | AEM feature | Load | On failure / stop |
| --- | --- | --- | --- | --- | --- | --- |
| 0 | **Trigger**: console "Run" or scheduled run | Request, settings, quota ledger | Run record `QUEUED` | Sling servlet (Author only), `JobManager.addJob`; Sling scheduled jobs (`JobBuilder.schedule()`) | ms | Invalid → the console never sends it (section 7); cap reached → 429 + next allowed time; nothing queued |
| 1 | **Prepare** `audit/prepare` | Settings, run modes, quota ledger | Quota entry (atomic, 6.7), lock, frozen settings, `RUNNING` | Service user, `SlingSettingsService`, OSGi `AuditRunCap` | Tiny | Cap reached / lock held → `REJECTED` + Inbox notification |
| 2 | **Components** `audit/components` | `/apps/<project>/components` | `stage/components.json.gz` | `ComponentManager`, JCR; reuses Inventory's scanner | Small (code image) | Retry this stage |
| 3 | **Content** `audit/content` | Index results only (section 9.2): resource types used and their counts (facets), the nodes of each resource type, template and fragment references; page list; each page's `jcr:content` **node** (not its subtree); templates and policies under `/conf` | `stage/usage.ndjson.gz`, `stage/pages.ndjson.gz` + checkpoint | Oak queries on the custom index and OOTB indexes, traversal forbidden; JDK MXBeans for back-off | **The heaviest step**, but reads index hits instead of whole content trees; rate-limited, batched, lowest priority | Retry resumes from the checkpoint; stop → `STOPPED` + notification |
| 5 | **Analyse** `audit/analyse` | Stage files only | `analysis.json.gz`, `summary.json` | Pure Java, Gson | CPU only | Retry |
| 6 | **Report** `audit/report` | Analysis, summary, previous summary (trend) | Two `.xlsx` | Apache POI SXSSF (shipped with AEM) | CPU + temp disk | Retry; POI missing → CSV + Markdown |
| 7 | **Finalise + notify** `audit/finalise` | Run record | `SUCCEEDED`, stage files deleted, lock released, Inbox tasks (ids kept on the run) | `TaskManager` Notification (verified on the Cloud SDK) | Tiny | Retry; notification fallbacks per ARCHITECTURE.md 5.4 |
| 8 | **Consume** | Stored run record and files | none | Granite UI console; download servlet checks the reader group and streams | One file | n/a |
| 9 | **Housekeeping** `audit/housekeeping` (daily) | Known paths only | Deletes expired data | Sling scheduled job (section 8) | Tiny, capped | Next day |

### 6.4 Job queue

OSGi factory config `org.apache.sling.event.jobs.QueueConfiguration~dept-addons-audit`, **only in `config.author`**:
`queue.topics=dept/addons/audit/*`, `queue.type=ORDERED`, `queue.maxparallel=1`, `queue.priority=MIN`,
`queue.retries=3`, `queue.retrydelay=60000`, `queue.keepJobs=false`. The ordered queue runs one stage at a time
(housekeeping included, so it never overlaps a run); the lock node also guarantees one run across Author pods.
States: `QUEUED → RUNNING (stage n of 6) → SUCCEEDED | FAILED | STOPPED | REJECTED`; progress mirrored on the run record
so the console never asks the job engine. Stop: `JobManager.stopJobById`, effective at the next batch.

### 6.5 Run folder (the contract between stages)

```
/var/dept-addons/audit/
    quota                                   run-cap ledger (6.7)
    lock                                    held by the running run
    runs/<project>/<runId>/                 run record: status, stage, requestedBy, options, times, counters, task ids
        settings.json                       frozen settings and benchmarks of this run
        stage/components.json.gz            deleted on success
        stage/usage.ndjson.gz + checkpoint  deleted on success
        stage/pages.ndjson.gz               deleted on success
        analysis.json.gz                    technical result (re-render a report without reading AEM again)
        summary.json                        business metrics (trend for the next run)
        Technical-Audit-<project>-<date>.xlsx
        Business-Summary-<project>-<date>.xlsx
```

Plain files in `/var`, **not the DAM**: no asset processing, renditions or metadata workflows, never replicated.

### 6.6 AEM back-end features used, and deliberately not used

| Feature | Use |
| --- | --- |
| Sling Jobs (`JobManager`, `JobExecutor`, queue config) | All processing, stage chaining, retries, progress, stop |
| Sling scheduled jobs | Scheduled audits in an off-peak window; daily housekeeping |
| Granite `TaskManager` Notification | "Your audit is ready / was refused" |
| Service user + repoinit (Author only) | Least-privilege read and `/var` write |
| Granite UI (Coral) console | Configure, run, status, Business Summary view, download |
| Apache POI (bundle in AEM) | Both Excel reports, streaming |
| OSGi config per run mode | Run cap (fixed in git); kill switch, speed limit, max run time, housekeeping limits |
| Custom Oak index `dept.componentAudit-custom-1` | Usage, templates, Experience Fragment references, resource types in use (section 9.2) |
| OOTB Oak index `cqPageLucene` | Page lists (section 9.1) |
| AEM Workflow | **Not used** for processing (heavier, meant for content approval); last notification fallback only |
| DAM | **Not used** for reports |
| Resource change listeners / real-time events | **Not used** |
| Email (Day CQ Mail Service, `MessageGatewayService`) | Business Summary to readers without an AEM login (section 7.3); needs SMTP egress via Cloud Manager advanced networking per client |

### 6.7 Run cap per environment (enforced in the back end)

The cap limits **frequency**; the lock limits **concurrency**. Together: one run at a time, and only a few per period.

| Environment | Max runs | Rolling window | Config folder |
| --- | --- | --- | --- |
| Production | **1** | **72 h** | `config.author.prod` |
| Stage | **5** | **24 h** | `config.author.stage` |
| Dev / RDE | 5 (proposed) | 24 h | `config.author.dev` |
| No environment run mode (fallback) | **1** | **72 h** | `config.author` |

OSGi config `com.dept.addons.core.audit.AuditRunCap` (`maxRuns`, `windowHours`), committed in git with **fixed values,
not `$[env:...]` placeholders**: a change needs a code review and a pipeline. The fallback is the production value, so an
unknown run mode **fails closed**.

1. **Rolling window**, not calendar day.
2. **Authoritative check in the `audit/prepare` job** (the servlet check is a courtesy). Jobs from the scheduler, retries,
   replays after a restart or other code all pass through `prepare`; no later stage runs without a ledger entry.
3. **Atomic across Author pods**: one ledger node, one multi-value property of `runId@startTime`; read, prune, check,
   append, save in one save. Concurrent saves conflict in Oak; the loser ends `REJECTED`. No in-memory counter.
4. **A started run counts whatever its outcome**; stage retries and `prepare` re-runs of the same `runId` count once; a
   refused run does not count.
5. **Scheduled runs use the same cap**; the console refuses a schedule that would exceed it.
6. **Hard limits in code**: `maxRuns` 1-24, `windowHours` 1-720; anything else falls back to 1 in 72 h and logs an error.
7. **Tamper resistance**: only the service user writes the ledger; repoinit denies `jcr:write` on
   `/var/dept-addons/audit` to `everyone` and `administrators`; CRXDE Lite is not available on Stage and Production;
   no override button in v1.
8. **Clock**: server UTC of the pod running `prepare`.

Console: "Runs left: *n* of *max* in the last *h* hours; next run allowed at *time*". Tests with a fixed clock: window
boundary, exactly `maxRuns`, retries not double counted, failed runs counted, invalid config falls back, concurrent save
conflict rejects one run.

## 7. Admin console

### 7.1 Layout (same as the Component Library Setup console)

Tools > DEPT Addons > **Component Audit**, Author only. Same shell and components as the Inventory console: Coral tabs,
plain-English labels, a one-line help text under every field, a `data-tip` tooltip with an example, sticky **Save** bar at
the bottom, unsaved-changes warning, the same tokens and spacing. Settings stored at
`/conf/dept-addons/component-audit/settings` through the same settings-store pattern as Inventory. Checked by browser
screenshot at every phase, never only by mocks.

### 7.2 Fields

| Tab | Field | Help text (shown) | Validation in the console |
| --- | --- | --- | --- |
| Scope | Project | "The project whose components are audited." | Required; must have `/apps/<project>/components` with at least one component |
| | Site content folders | "Pages under these folders are read. Filled from the project; change only if the site lives elsewhere." | 1-20 entries; each exists, is under `/content`, not under `/content/dam` or `/content/experience-fragments`; no duplicates or overlaps |
| | Template folder | "Where the project's templates and policies live." | Exists; contains `settings/wcm/templates` |
| | Include Experience Fragments | "Also report fragments and where they are used." + folder | Folder exists when on |
| Reports | Technical Audit / Business Summary | "Which reports this run produces." | At least one ticked |
| | Notify technical readers / business readers | "AEM group notified in the Inbox when the report is ready." | Group exists |
| | Keep reports | "Keep the last N runs, and none older than D days." | N 1-20, D 7-365, whole numbers |
| Benchmarks | Amber / Red per metric | "When this metric turns amber or red in the Business Summary." | Numbers in range (0-100 for %); amber before red in the metric's direction; "Reset to defaults" |
| Schedule | Off / Every N days / Weekly on a day, at a time | "Runs automatically in a quiet hour." No cron typing | Must fit this environment's run cap; shows the next three run times |
| Runs | Run now | Shows why it is disabled, if it is | Disabled while settings are unsaved or invalid, the cap is used up, a run is active or the add-on is switched off; confirmation during working hours |
| | Runs list | Started, by, status in plain words, duration, pages read, two downloads, Stop | Read only |
| | Environment (read only) | Runs left and next allowed time, speed limit, max run time, add-on on/off, storage used | Values come from OSGi; not editable here |

### 7.3 Email to business readers

- Console, **Reports** tab: "Email the Business Summary to" (addresses, one per line, 0-20, each a valid address;
  help text: "For people without an AEM login."). Shown only when the environment's mail service is configured; otherwise
  the field says so in plain words instead of failing later.
- Sent in the **finalise** stage on Author through AEM's `MessageGatewayService` (Day CQ Mail Service): subject, the
  headline metrics as an HTML table, and the Business Summary file attached (decision 2). The Technical Audit is never
  emailed (technical readers use AEM).
- Per client: SMTP host and credentials in the Day CQ Mail Service OSGi config with `$[env:...]` / `$[secret:...]`, and
  SMTP egress through Cloud Manager advanced networking (port forwarding). Documented as a setup step.
- A failed email never fails the run: the run stays `SUCCEEDED`, the run record says "email not delivered", the requester
  gets an Inbox notification about it.

### 7.4 Validation and errors

- **One validator**, used by the console (live, while typing, through a `validate` endpoint as in Inventory, including
  repository checks and look-alike suggestions) **and** by every back-end entry point. Save and Run stay disabled until
  everything is valid, so a user never reaches a back-end refusal through the console.
- A request that bypasses the console gets the **same plain message**, never a stack trace.
- An unexpected server fault shows one friendly line ("Something went wrong on the server; nothing was changed.
  Reference: *id*") and the details go to the log under that id.
- Job outcomes are shown in plain words (`REJECTED` → "Not started: the limit of 1 run in 3 days is reached; next run
  allowed on ...").

## 8. Housekeeping (repository health)

Everything the add-on stores, and what removes it:

| Stored | Where | Kept | Removed by |
| --- | --- | --- | --- |
| Run record, reports, analysis, summary | `/var/dept-addons/audit/runs/<project>/<runId>` | Last N runs and at most D days (console) | Housekeeping |
| Stage files | `.../<runId>/stage/` | Until the run succeeds; 24 h for failed or stopped runs | Finalise; housekeeping |
| Quota ledger entries | `/var/dept-addons/audit/quota` | Length of the window | `prepare` prunes; housekeeping |
| Lock | `/var/dept-addons/audit/lock` | While a run is active; stale after max run time + 1 h | Finalise; housekeeping |
| Inbox notifications | Granite task storage, via `TaskManager` | 30 days | Housekeeping, **by the task ids stored on the run** (`TaskManager.deleteTask`), no search |
| Sling job nodes | Sling's job storage | While queued or running | Sling itself (`queue.keepJobs=false`) |
| Scheduled job definitions | Sling's scheduled-job storage | While a schedule is on | Console when the schedule is turned off; housekeeping removes orphans of our topics |
| POI temp files | Pod's local temp disk | During the report step | `SXSSFWorkbook.dispose()`; housekeeping deletes leftovers with our prefix |
| Settings | `/conf/dept-addons/component-audit/settings` | Permanent (configuration) | Not purged |

**Housekeeping job** `audit/housekeeping`: Sling scheduled job, daily at an off-peak time (OSGi, default 03:30), on the
same ordered queue (never overlaps a run), Author only. Reads **only known paths** (no queries), deletes in batches of
100 nodes per save with a pause, at most 2,000 nodes per day (the rest the next day), logs what it removed, and records
storage used per project for the console. A warning shows in the console when the add-on's storage passes a limit
(OSGi, default 200 MB).

## 9. Indexes and Publish isolation (VERY STRICT)

**Owner decisions, 2026-11-27:** the audit uses **custom Oak indexes**; Component Inventory's existing index is **kept**.

### 9.1 Every query is index-backed

Every query carries `OPTION(TRAVERSAL FAIL)`, so Oak **refuses** to run it instead of traversing; results are partitioned
by sub-folder so no query reads more than 100,000 nodes (a query that hits the limit is split). A unit test fails the
build if any query in the audit package lacks the option. Phase A records the `explain` plan of every query on the local
SDK. Anything that is not a query is a direct read of a known path (`/apps` components, a page's `jcr:content` node,
`/conf` templates and policies, `/var` run data).

| Need | Query (JCR-SQL2, all with `OPTION(TRAVERSAL FAIL)`) | Index |
| --- | --- | --- |
| Resource types used under a site, with counts | `SELECT [rep:facet(sling:resourceType)] FROM [nt:unstructured] AS n WHERE ISDESCENDANTNODE(n, $root) AND [sling:resourceType] IS NOT NULL` | custom (facets) |
| Nodes of one resource type (usage, page map, unresolved types, legacy) | `... FROM [nt:unstructured] AS n WHERE ISDESCENDANTNODE(n, $root) AND n.[sling:resourceType] = $rt` | custom |
| Pages per template | `... FROM [cq:PageContent] AS c WHERE ISDESCENDANTNODE(c, $root) AND c.[cq:template] = $template` | custom |
| Experience Fragment references | `... FROM [nt:unstructured] AS n WHERE ISDESCENDANTNODE(n, $root) AND n.[fragmentVariationPath] IS NOT NULL` | custom |
| Pages of a site; XF pages | `SELECT [jcr:path] FROM [cq:Page] AS p WHERE ISDESCENDANTNODE(p, $root)` | OOTB `cqPageLucene` (50,135 pages in 183 ms measured) |

With the index the audit **no longer reads whole `jcr:content` subtrees**: the page-to-component map is built from index
hits (the page is the path before `/jcr:content`), and only each page's `jcr:content` node is read for its properties
(published, last modified, live copy, language). Far fewer reads on Author than the tree walk.

### 9.2 The index

**A separate audit index** (owner, 2026-11-27): `dept.componentAudit-custom-1`, next to Inventory's untouched
`dept.componentUsage-custom-1`. The two add-ons stay independent (either can ship, change or be removed alone). Cost,
accepted by the owner: `sling:resourceType` under `/content` is indexed by both, so that part of the indexing work is
done twice on Author and on Publish.

| Setting | Value | Why |
| --- | --- | --- |
| `type`, `compatVersion` | `lucene`, `2` | Cloud Service requirements |
| `async` | `[async]` only, **no `nrt`/`sync`** | Background lane only, no per-save work, no near-real-time copies on each pod |
| `includedPaths` = `queryPaths` | `[/content]` | Must match (Adobe skill: a mismatch silently returns fewer results) |
| `excludedPaths` | `[/content/dam]` | The DAM is the largest tree and holds none of these properties; keeps the index small on both tiers |
| Index rules | `nt:unstructured`: `sling:resourceType` (property index, `facets=true`), `fragmentVariationPath`; `cq:PageContent`: `cq:template` | Every query names the node type, as the rules require |
| Every property | `analyzed=false`, `propertyIndex=true`, no `nodeScopeIndex`, no aggregates, no full text | Exact lookups only; smallest possible index |
| Facets | `secure=insecure` (`statistical` if security asks) | Only the service user runs facet queries; avoids an ACL check per hit |

**To verify in phase A:** that the facet query returns correct counts (Adobe's skill warns facets are strict about
node-type scoping), that Oak picks the audit index (not Inventory's) for the audit queries, and the index size on the local SDK.

### 9.3 What this means for Publish (accepted by the owner)

On AEM as a Cloud Service, index definitions are deployed to **both Author and Publish**; there is no Author-only index.
So, with this decision:

- **No audit code ever runs on Publish** (9.4).
- **Oak itself maintains the index on Publish**: the async indexer updates the few indexed properties when a page is
  replicated. This is Oak's own background work, not audit processing; it already happens today for Inventory's index,
  and the audit index adds a second, similar one. The initial build happens during the Cloud Manager deployment, **before** the
  blue-green switch, so serving is not affected.
- The settings in 9.2 (async only, DAM excluded, exact-match fields, no full text) keep that work as small as it can be.

### 9.4 No audit processing on Publish: the guards

1. **Every OSGi config of the add-on lives only in `config.author*`** and every component uses
   `configurationPolicy = REQUIRE`: servlets, jobs, scheduler, housekeeping, queue config are not registered on Publish.
2. **Run-mode guard in every entry point** (`RunModes.isAuthor`): if one were ever active on Publish it logs and does
   nothing.
3. **Service user and its mapping only on Author**.
4. **Nothing replicated** (`/var` data is never activated; no `Replicator` use in the audit package), **no Dispatcher
   rule**, console and servlets not reachable through the Dispatcher.
5. **Build-time test**: fails the build if an audit PID appears outside `config.author*`, if the audit code references
   `Replicator`, or if any `_oak_index` definition other than the two approved ones appears or breaks a rule in 9.2
   (`async` not `[async]`, analysed property, full text, `includedPaths` ≠ `queryPaths`, `compatVersion` not 2).
6. **Author-side indexing of the reports**: AEM's OOTB full-text index is expected to exclude `/var`, so report binaries
   are not text-extracted; **to verify in phase A**.

## 10. Performance: zero-impact design

| Risk on AEMaaCS Author | Mitigation |
| --- | --- |
| Queries traversing or reading > 100,000 nodes | Only the queries in 9.1, all indexed, traversal forbidden, partitioned |
| Reading content evicts hot author data from the node-store cache | Index hits instead of whole content trees; one `jcr:content` node per page; rate limit, batches with pauses |
| Competing with authors | One thread, minimum priority; back-off on JVM load or heap; off-peak schedule; confirmation for "Run now" in working hours |
| Frequency | Run cap per environment (6.7) |
| Long runs vs deployments / pod replacement | Per-stage retry with checkpoint; max run time; stop between batches |
| Heap | Compact structures; stage data streamed to gzip files; POI streaming (100k rows in 0.8 s measured) |
| Repository growth | Housekeeping (section 8) |
| Misbehaving at a client | Kill switch per environment |
| Publish | No audit code (9.4); Oak maintains one lean audit index (9.3) |

**Proof (acceptance):** local SDK, then a client Dev environment on Cloud Service, the audit running while a script loads
the Author; Author p95 response time stays within an agreed margin (proposed +10%). The real speed on a Cloud Author is
unknown until measured there; that sets the default speed limit. Then Stage, then Prod. **Incremental runs** (re-read
only pages whose `cq:lastModified` changed, full run weekly) are a later optimisation.

## 11. Out of scope

AEM 6.5 / AMS; any audit code on Publish or the Dispatcher; content-package or offline input; Sling
Model detection; Content Fragments and their models (owner, 2026-11-27: not in v1); duplicate detection for templates and XFs; SEO, accessibility or page performance audits; automatic
fixes.

## 12. Phases

| Phase | Delivers | Done when |
| --- | --- | --- |
| A | Branch; queue config; run record and states; lock; run cap and ledger; kill switch; stage chaining with empty stages; Inbox notification; housekeeping job; Publish guards and build-time test; console shell (tabs, Save bar, validator, Runs tab); audit index + `explain` of every query + facet check; `/var` full-text check | An empty run goes QUEUED → SUCCEEDED on the local SDK, notification arrives, stop / restart / cap / kill switch proven, nothing registered on Publish, console screenshot checked |
| B | Components stage and analysis (classification, dialogs; duplicates if kept) | Matches the oracle |
| C | Content stage: throttled read with checkpoint, usage, pages, templates, XFs, unresolved | Matches the oracle on one real project |
| D | Technical Audit workbook + CSV fallback | Report downloaded and opened |
| E | Business Summary workbook + console view, site matrix, health scores, trend | Owner reviews it with an account/PM user |
| F | Load proof (local + client Dev); email delivery; schedules; incremental runs | Footprint within margin; owner sign-off |

## 13. Decisions

**Decided (owner, 2026-11-27):** duplicates kept; Recommendations sheet dropped, one action sentence per metric; custom
indexes used, as a **separate** audit index next to Inventory's (kept); Business Summary to AEM users **and by email**;
usage counts **all Author pages** with a "published" column and filter; **Content Fragments not in v1**.

**Open:**
1. Stage-per-job chaining with checkpoint resume (recommended).
2. Email: attach the Business Summary file (recommended, readers have no login) or headline metrics in the body only.
3. Business Summary format: Excel + console view (recommended); PDF later if needed.
4. Acceptance margin for Author response time (proposed p95 within +10%).
5. Run cap: Dev/RDE values (proposed 5 per 24 h); cap per environment (recommended) or per project; failed runs count
   (recommended).
6. Housekeeping defaults: keep last 10 runs / 90 days, notifications 30 days, storage warning at 200 MB.
