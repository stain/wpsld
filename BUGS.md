# Bugs and requests to work through

Reported while trying the entity tree and icons (November 2026), kept here
to do one at a time. Longer-term plans are in [PLAN.md](PLAN.md).

## Bugs

- **Remove disabled for the first entity of a type**: reported with a type
  chosen in the type selector. Not reproduced: clicking the first entity
  of a type and choosing Remove works in tests, also on the ROHub crate
  below. There, the root dataset is also typed File, so it is listed first
  under Dataset, File and CreativeWork, where Remove is rightly disabled.
  Needs the steps that show it.
- **The "Entities" heading in OS/2 Warp dark** is dark grey on the dark
  sidebar, barely readable. Not reproduced on Linux: the label takes
  `.label`'s `-warp-text` (#e4e4e4), also after switching style and
  colours while open. Maybe Windows only (as the cut-off dialog text was);
  needs a screenshot, and whether the colours were Dark or Same as System.
- **Menus open away from the menu bar after a DPI change (Windows)**:
  after the window went to a display with a higher scale, File's menu
  opened about 240 px right of and 80 px below File, "hanging", and the
  mnemonic underlines were drawn too low (`debug/Screenshot 2026-11-13
  140920.png`, JavaFX 27.0.1). JavaFX's, not ours, as far as known: still
  open are JDK-8251912 (a Stage doesn't take up a change of its screen's
  scale, e.g. in Settings while running; its workaround: move the window
  to another screen and back) and JDK-8301386 (popups offset where two
  screens of different scales meet); JDK-8346281 and JDK-8371302, fixed
  in JavaFX 26, are in ours. Not reproducible headless (one screen, scale
  1). It happened when the external monitors were disconnected, so that
  Windows moved the window to the laptop's own screen. Left to JavaFX
  for now; if it needs a workaround of ours, perhaps re-showing the
  stage when its `outputScaleX` changes.

- **Large crates slow** (*done* for the form, typing and undo): a COMPSs
  workflow run crate from WorkflowHub (workflow 780, 1835 entities, 1813
  of them files in the root's `hasPart`, 1 MB of JSON-LD) took 174 s to
  open, 6 s to select a file, 0.6 s a keystroke. Now 2.2 s, 0.7 s and
  0.1 s: a field shows its first 20 values, and the others 100 at a time
  on asking (kept as they are meanwhile); a reference's choices of the
  crate's entities are filled once its list is opened or typed in (a
  combo box lays out a cell for each item to size itself);
  `Crate.get` by an index (it went through all entities, for each of the
  root's parts in the preview); `CrateTerms.classDef` remembered; the
  JSON-LD tab filled only when shown, once typing pauses. Left: most of
  the rest is JavaFX laying out the form (a File's has many fields); to
  try with LDaCA's larger collections (see PLAN.md), as integration
  tests reading them from the web, as their licences don't allow
  bundling them.
- **Typing slow in a large entity** (*done*): typing in the root's
  description of ICE-AUS (hundreds of parts) took 0.2 s a key, as the
  Preview tab was made again for each, adding each part's link one at a
  time (JavaFX checks each child added against all the others). Now the
  preview is made again once typing pauses, its values added at once,
  and at most 100 of a property shown, with Show all; opening ICE-AUS
  also went from 3.9 s to 1.75 s.
- **Selecting an entity slow in large crates** (*faster*): most of the
  time was JavaFX making and styling the form's controls: an open "From
  CreativeWork" group made all 109 of its fields, each empty reference
  with a drop-down, buttons and a New menu (some 6000 of a form's 8000
  nodes). Now a vocabulary group opened because the entity uses some of
  its properties shows only those, with Show all for the rest (the search
  still finds them all), and each field's description is made when its ?
  is pressed. Selecting a file of the COMPSs crate went from 0.7 to
  0.27 s, an ICE-AUS entity from 0.76 to 0.2 s, a root of 3000 parts
  from 1 to 0.3 s.
- **Typing slow in a large crate, letter by letter** (*done*): typing
  with pauses, as people do, cost 120 to 330 ms of the JavaFX thread a
  letter in ICE-AUS's and COMPSs' root description (an empty crate's: 13
  ms). Mostly not the typing: the entity list laid itself out again on
  every frame (about 60 a second) while a field had the caret, as its
  cells were each as wide as their text, and measuring more of its
  thousands of rows changed their width again, never done; now its cells
  are as wide as the list, long names cut off with … Also: the JSON-LD tab
  shows the selected entity's JSON-LD rather than the whole crate's
  (megabytes laid out again at each pause), the whole crate's in View >
  Crate JSON-LD…; the preview makes again only its parts that changed;
  a vocabulary group shown briefly leaves out the header's properties
  (the root's parts were shown twice). Now about 19 ms a letter with the
  preview, 40 to 50 ms with JSON-LD, and 3 ms of every 600 idle (was 80
  to 190).
- **Text in a language saved as its JSON** (*done*): a value such as
  `{"@value": "Hei", "@language": "no"}` showed in its field as that JSON,
  and typing in any field of the property saved it back as text,
  `"{\"@value\": …}"`. Now the field shows its text with the language
  (or datatype) beside it, kept when edited, and values not edited are
  kept as they are, whatever they are; the preview shows "Hei (no)".
- **`@reverse` dropped on opening** (*done*): links written with
  `@reverse` (allowed in JSON-LD, not in flattened RO-Crate JSON-LD) were
  ignored with a warning, so lost on saving; now made links of the
  entities they come from, as JSON-LD flattening does, with a warning.
  Likewise in the JSON-LD tab. The RO-Crate specification (1.2, 1.3) says
  nothing of `@reverse`, `@language` or typed values, only that its
  JSON-LD is flattened, with references as `{"@id": …}` alone.
- **Adding several entities edited each in turn** (*done*): adding files
  or pasting entities selected them one by one, so that the form and
  preview were made for each (thousands in a large crate); now they are
  selected at once, with no form ("37 entities selected: select one to
  edit it"), as after removing the entity edited, which used to stay in
  the form. A type chosen above the list that hides the entity edited
  still keeps its form, as it is selected again when listed again.
- **Long reports didn't fit on the screen** (*done*): Repair Crate's
  report of thousands of changes grew taller than the screen, its OK
  button out of reach. Long reports (Repair Crate, Update File Details,
  Paste) now scroll in a text area that can be copied from, listing every
  change rather than the first ten.
- **The list scrolled after right-clicking a file** (*done*): in a
  large crate's folder, right-clicking a file not in the crate after
  scrolling down kept the selection but moved the list; selecting a row
  already shown no longer scrolls. A file or folder not in the crate,
  selected, now shows no form or preview but "Not in the crate" with the
  actions to add it.
- **Renaming to an ORCID iD in another form didn't merge** (*done*):
  renaming `#person3` to `0000-0002-…` (or `http://orcid.org/…`) while
  the person imported from ORCID was in the crate as
  `https://orcid.org/…` made a second entity; ORCID iDs, ROR identifiers
  and DOIs are now compared by their `https://` address, and merging is
  offered as for the same `@id`.
- **"Nothing new" from Metadata from the File was confusing** (*done*):
  now one message for a kind of file wpsld reads that said nothing new,
  and another, listing the kinds it reads, for one it doesn't.
- **Expand and collapse only by keys** (*done*): Expand, Expand All,
  Collapse and Collapse All are on the right-click menu of Entities by
  Folder and by Part, for all the rows selected; Collapse All was
  missing (`/`, also on the keypad, as `+ * -`).
- **Dangling `#propertyvalue-N` references** (*explained*): a crate seen
  in testing had thousands of references to `#propertyvalue-N` entities
  not in the crate. Made on purpose, as a stress test, by copying and
  pasting PropertyValues over and over; not a bug.
- **Adding many files as parts is slow** (*faster*): in an attached
  crate's folder of many files, selecting several (grey, not yet in the
  crate) subfolders and choosing Add to hasPart from the context menu
  took a while, with no progress. 3000 files in 30 folders took 8.9 s,
  now 1.1 s: each file added with its `@id` rather than renamed (which
  looked through every reference), each dataset's `hasPart` set once,
  PRONOM's formats found by extension, and the tree selecting them all
  in one walk. Most of the rest is reading each file's start for its
  format; for more, show the busy pointer, or progress (a job, see
  `Jobs`). (Renamed Add File(s) to Has Part, done.) Perhaps a third
  action, **Add Folder with Its Contents**: a Dataset for the folder and
  each folder in it, and all their files as parts, recursively; it needs
  the speed and progress above first, as a folder may have thousands. In
  the Crate menu as well as the right-click menu, as the other two are.
- **Copying files in asks for the folder with the system's folder
  chooser**: Insert > Files from outside the crate's folder opens a
  second, similar-looking dialog, the platform's folder chooser, to
  choose where in the crate to copy them, which allows going outside the
  crate (then asked again) and is confusing right after the file
  chooser. Choose the target with our own dialog instead: the crate's
  folders as a tree (as View > Entities by Folder has them), the crate's
  folder at the top, with New Folder…, and nothing outside it.
- **Known limits of the crate's own and guessed terms**
  (`CrateDefinedFields`, branch `masp-match-all-types`), untried in the
  application itself, only in tests:
  - Only `rdfs:Class` and `rdf:Property` definitions are read, not
    `DefinedTerm`, which RO-Crate also allows for ad hoc terms.
  - A definition or rule with a local `@id` (`#siteName`) and no
    `prov:specializationOf` matches nothing, as MASP has it; a crate
    whose context maps a term to such an `@id` gets no fields for it.
  - The crate's types are expanded with its `@context` from the bundled
    contexts only (`Crate.jsonLdContext()`), not a remote one.
  - The definitions are read again each time a form is shown, from the
    whole crate: may be slow for crates of many thousands of entities.
  - An entity's own undefined properties are now editable guessed
    fields rather than read-only under "Not properties of…", so its
    "Suggest type" buttons no longer count them.
  - A profile's field keeps its place and group when the crate defines
    the same property, taking only the crate's description; a crate's
    `sh:minCount` on it is then not checked.
  - Guessed property names that are not IRI references (spaces) get an
    IRI of `#` and the name URL-encoded; guessed types with such names are
    not offered.
  - Add Type writes a crate-defined type as the crate's `@context`
    compacts it; with several terms for one IRI, the first.
- **datePublished with a time but no offset invalid** (*done*):
  `2026-11-13T08:58:07.1382234` (.NET's round-trip format, a local time)
  was a problem for Check, which took a date or a date and time with an
  offset only, and the date field marked it invalid (red) and, once
  touched, removed it: it took `YYYY-MM-DD` only. ISO 8601 allows a local
  time, so both now take a date, or a date and time with or without an
  offset (`CrateChecks.isIsoDate`); the field keeps the time as typed until
  another date is chosen.
- **wpsld-cli's bullets and arrows garbled in a Windows console**
  (*done*): `wpsld-cli repair .` in PowerShell showed `ÔÇó` for • and
  `ÔåÆ` for →: UTF-8 read as the console's code page (850). picocli
  4.7.7 takes the console's encoding from `sun.stdout.encoding`, which
  Java 19 and later no longer set (it is `stdout.encoding` now), so it
  wrote UTF-8. Now written in the encoding of `System.out` and
  `System.err`, with •, → and the like as `*`, `->`… where the code page
  lacks them.

## Opening crates from repositories (found 2026-11-19)

Found by trying opening crates from KU Leuven's, DataverseNO and HUN-REN's
Dataverses, Zenodo, WorkflowHub, ROHub, UK CEH, RADAR, OneStop4WildLIVE and
MLentory (see "Repositories tried" in [PLAN.md](PLAN.md)); to do one at a
time. Mostly not wpsld's faults, but what wpsld says and does about them is.

- **A document that is not a crate is handed back as the crate**: UK CEH
  claims the RO-Crate profile and gives its own metadata; Zenodo's and
  DataverseNO's `describedby` are their own records and exports. The
  editor then says "No @graph array", which is true but does not say that
  the repository has no RO-Crate. Needs the prober (`CrateProbe`: JSON, an
  `@graph`, a metadata descriptor `ro-crate-metadata.json` or
  `.jsonld` with an `about`) and, when none of the candidates is one, a
  message saying so, and what the repository did give.
- **Failures read alike but are not**: *refused* (RADAR's crate export, HTTP
  403 to non-browser requests, also for a second dataset), *blocked* (HUN-REN's
  Dataverse, behind the bot wall Anubis: a `302` with no `Location`, which
  Java reports as "Invalid redirection"), *did not answer* (ROHub: a
  request timed out, which does not say which, after 20 s; its crate
  download answers 504 and content negotiation 503) and *not a crate*. Each
  should say which, with the address, as `Retrieved.steps` lists what was
  tried; for refused and blocked, say who refused and that a person can
  download the crate in a browser and open the file. **Never** retry with
  other headers to get past a refusal or a bot wall, or solve its challenge:
  they are the repositories' decisions.
- **No `User-Agent` of our own was sent by `CrateRetriever`**, the root probe
  and the profile registries (Java's default instead) *(done 2026-11-19)*:
  every request wpsld makes now sends `wpsld/<version> (https://github.com/stain/wpsld)`,
  from one place (`no.s11.wpsld.util.UserAgent`, the version filled in by the
  build from `gradle.properties`): retrieving crates and the link sets and
  pages that leads to, after redirects too, looking for a crate's files, the
  profile registries, ORCID, ROR, DOI, GeoNames, Check Web Availability and the
  map tiles, and the update scripts' `curl`. The lookups no longer take
  a user agent to be given another (`new ORCID(http, timeout)`), and tests
  check each (`TestUserAgent`, `TestLookupsUserAgent`) and that the value is as
  RFC 9110, section 10.1.5, has it, a product and a comment (`TestHttpHeaders`).
- **RO-Crate 1.2's drafts are unknown contexts**: OneStop4WildLIVE's crate
  has the context `https://w3id.org/ro/crate/1.2-DRAFT/context`, not
  in `ContextCache.bundled()`, so every term warns "not defined by the
  @context, so not understood" and the forms know none of them. Take
  `1.2-DRAFT`, `1.2-RC*` and the like (and `1.3-DRAFT`) as the bundled
  release of that number, saying so in a warning once, rather than a warning
  per term; likewise a context by address that is not bundled and cannot be
  fetched (no network, a timeout): fetch it as a job when opened from the
  web, within limits.
- **"More than one metadata descriptor" for a root with an `@id` that is
  an address ending in `/ro-crate-metadata.json`** (MLentory's: the root
  dataset's `@id` is the metadata file's own address, which is allowed, as
  the root's `@id` may be any absolute URI): `CrateReader.descriptors` takes
  every entity whose `@id` ends with the file's name for a descriptor
  (as a detached crate's `<prefix>-ro-crate-metadata.json` may be). The
  descriptor is the one whose `@id` is *exactly* `ro-crate-metadata.json` (or
  `.jsonld`, RO-Crate 1.0); an entity that another's `about` names is the
  root, not a descriptor. The same crate has `@dcterms` in its context (not a
  keyword) and `@vocab` set to the context's address: warnings, correctly,
  and the publisher's to fix.
- **A crate with an entity whose `@id` is an array does not open** (KU
  Leuven's: a folder named with spaces, `["New%20Patient…/", "New Patient…/"]`):
  `CrateReader` drops it as an error ("has no @id", which is not what is
  wrong) and the editor refuses to open a crate with errors. To decide, in
  this order: say what is wrong (an `@id` that is an array of 2 strings); open
  a crate whose errors are only entities that were dropped, with them listed as
  warnings, rather than not at all; and take the first string as the `@id` and
  the others as `sameAs`, written back as one (Repair Crate). Tell
  Dataverse's exporter project (`gdcc/exporter-ro-crate`, as far as known).
- **Java does not trust some European academic sites** with the JDK of this
  container (conda-forge OpenJDK 25.0.2: HARICA's 2015 roots, not
  `HARICA TLS RSA Root CA 2021`, under which GEANT TLS issues, e.g.
  KU Leuven's `rdr.kuleuven.be`): `PKIX path building failed`. The
  runtime image `jlink` makes carries the JDK's `cacerts`, so check that of
  the JDK the release workflow builds with has both 2021 roots
  (`keytool -list -cacerts | grep -i harica`), and say in the failure that the
  certificate is not trusted by this Java, and signed by whom.

## Repair Crate

- **Types written as IRIs**, e.g. ROHub's `http://schema.org/Person` and
  `http://schema.org/DefinedTerm`, written by the names the context gives
  them (`Person`) (*done*, `TermRepairs.typeNames`, also `https:` and
  `schema:`).
- **References written as text** (*done*, `Crate.referencesFromText`),
  reported for a ROHub crate: values such as `"{\"@id\": \"https://…\"}"`,
  a JSON object as a string, rather than the object. Not in the ROHub
  crate in `debug/` (its only text IRIs are its types, repaired above).
  Repair Crate now makes text that is, as a whole, a JSON object of an
  `@id` alone the reference it says (first, so that ORCID iDs and the
  like are then written as usual, and missing entities added), and says
  so; other text, also other JSON, stays.
- **Enumeration members written as text**, e.g. `"actionStatus":
  "PotentialActionStatus"`, as references, `{"@id":
  "http://schema.org/PotentialActionStatus"}`, where the property's range
  is that Enumeration (*done*, `TermRepairs.enumerationMembers`; the
  schema model now knows each Enumeration's members, for the drop-downs
  below). References to schema.org terms are no longer added as Things.

## Requests

- **Crate > Upgrade**: upgrade a crate from RO-Crate 1.1 to 1.2, and 1.2
  to 1.3 (one step at a time, each its own undo step), changing the
  descriptor's `conformsTo` and `@context`, and making the changes each
  version asks for, with the fixes and suggestions that Save's check and
  Repair Crate give (e.g. Bioschemas' `ComputationalWorkflow`, whose IRI
  changed between versions: `https://bioschemas.org/ComputationalWorkflow`
  to `https://bioschemas.org/terms/ComputationalWorkflow`). Likewise for
  newer versions of the profiles a crate conforms to, e.g. Workflow Run
  Crate 0.5 to 0.6 (which also meets the ComputationalWorkflow change and
  newer RO-Crate). Say what changed, as Repair Crate does.
- **Entities with the same `@id` in `@graph`** (*done*): not allowed in
  flattened, compacted JSON-LD, but crates do have them by accident.
  Opening one merges them, as JSON-LD flattening does, with a warning
  ("More than one entity with @id …, merged", `CrateReader`), as the help
  says (Opening crates written in other ways).

- **Cut, copy and paste of files into a folder, within a crate**: in the
  entity tree, cutting a File with a relative `@id` and pasting it into a
  folder should move the file there on disk, if the folder is a real one
  in an attached crate, renaming its `@id` (and the references to it) and
  moving it to that folder's Dataset's `hasPart`. Copy and paste should
  copy the file there, adding a File entity for the copy. Now Edit > Cut
  does nothing in the entity list, and pasting a File into its own crate
  is skipped as the same entity. Shares the moving with "Drag and drop
  within the tree" and the copying with "Copy and paste of files" in
  PLAN.md (which says that within one crate there is nothing to copy:
  update it). Ask before changing files on disk, with Replace, Keep Both
  or Skip for names taken.
- **Unknown types and properties used in the crate**: types in `@type`
  that neither schema.org, the RO-Crate context nor the profile define
  should be offered in Add Type, in a list of "Unknown types" (now
  `EntityEditor.otherTypes()` offers only the profile's and the
  context's). Their definition may be in the crate itself (`rdfs:Class`
  entities, RO-Crate's ad hoc terms, with `rdfs:label`, `rdfs:comment`,
  `rdfs:subClassOf`), or in a profile crate the crate `conformsTo` other
  than the one chosen: use it for the label, description and place in
  the tree when there is one. The same for properties: those used
  elsewhere in the crate, but not known for the entity's types, found by
  the property search to add. With an `rdf:Property` definition
  (`domainIncludes`, `rangeIncludes`), offered for those classes with a
  field of that range; without one, for any entity, as text or a
  reference as they are used. *Partly done:* the crate's own
  `rdfs:Class`/`rdf:Property` definitions are read as MASP rules
  (`CrateDefinedFields`): properties are fields of their `domainIncludes`
  types and subtypes, or of Thing without one (required with
  `sh:minCount`), the classes are offered as types, and types the crate's
  `@context` names are recognised. Types and properties used but defined
  nowhere are offered greyed, as guesses: the types in Add Type, the
  properties in a group "Used in the crate, defined nowhere" for entities
  sharing a type with where they are used, their kind of value guessed
  from the values. Still to do: a type or property defined in a profile
  crate the crate `conformsTo` other than the one chosen.
- **Repair: define the terms a crate uses but nothing defines** (TODO):
  Crate > Repair Crate (and `wpsld-cli repair`) could add an
  `rdfs:Class` or `rdf:Property` entity (RO-Crate's ad hoc terms, with
  `rdfs:label` as written, `domainIncludes` the types it is used with,
  `rangeIncludes` as `CrateDefinedFields` guesses it, and a term in the
  crate's `@context` if it has no IRI) for each type and property that
  `CrateDefinedFields.undefinedTypes`/`guessedFieldsFor` find, unless the
  profile defines it. But `CrateRepair.repair(crate, terms)` doesn't take
  the profile into account now: it would need the chosen profile (or the
  crate's `CrateProfiles`), so as not to define again what the profile
  has. Ask first, or list them for a `rdfs:comment` to be filled in, as
  the definitions would be guesses.
  Check (`CrateCheck`, so also `wpsld-cli check`) takes the profiles
  already, but reports only what the crate reader finds: terms the
  `@context` doesn't define and undefined prefixes (RO-Crate's MUST). It
  could also report, as RECOMMENDED, what RO-Crate 1.2/1.3 say under "Add
  local definitions of ad hoc terms": terms from outside schema.org that
  the context maps but neither the crate nor the profile defines ("ad-hoc
  terms SHOULD also include definitions in the RO-Crate"), and definitions
  without an absolute `@id`, `name` and `description`, or without the
  `rdfs:label` and `rdfs:comment` that SHOULD repeat them. The spec also
  allows `DefinedTerm` for such definitions, which
  `ProfileReader.readDefinitions` doesn't read yet. Repair's fix would
  then answer Check's issue.
- **CodeMeta**: read `codemeta.json` files (JSON-LD, context
  `https://w3id.org/codemeta/3.0`, mostly schema.org terms) to describe a
  SoftwareSourceCode or SoftwareApplication: name, description, version,
  author (with ORCIDs), license, codeRepository, programmingLanguage,
  softwareRequirements, dates, keywords, funding. A `codemeta.json` in
  the crate (or a folder of it) offers to describe its folder's entity;
  its terms mapped through the CodeMeta context, keeping what schema.org
  doesn't define (e.g. `codemeta:continuousIntegration`) as known
  properties. Also Insert > Software from a GitHub or GitLab URL:
  fetch the repository's `codemeta.json` if it has one, else build from
  its API (name, description, licence's SPDX id, homepage, topics as
  keywords, languages) and `CITATION.cff` (authors with ORCIDs, version,
  DOI), as the DOI and ROR lookups do: rate-limited, untrusted input,
  shown to confirm before adding. Perhaps write `codemeta.json` back
  from the crate's SoftwareSourceCode.
- **An entity from a web page's schema.org** (not now: a can of worms):
  Insert > From Web Page… reads the schema.org a page embeds, e.g. a
  `<script type="application/ld+json">`, also microdata (`itemscope`,
  `itemprop`) and RDFa, and offers its entities to add. Pages use
  schema.org loosely and in several ways at once, and their identifiers
  are all over the place (none, blank nodes, `#` ids relative to the
  page, the page's own URL for several things), so each would need
  checking and renaming before it is added; and the page is untrusted.
- **An icon for wpsld** (*done*): an open crate seen from above with
  linked data rising out of it, in the OS/2 logo's flat colours (blue,
  black, red, yellow, green, grey), not its shapes. `ui/src/icons/wpsld.svg`,
  with the launchers' `.png`, `.ico` and `.icns` and the windows' PNGs
  made from it by `scripts/update-icons.sh`; on every window (`AppIcon`),
  the About box, the README and the app images' launchers, `wpsld-cli`'s
  too.
- **The Windows app image failed to build** (*fixed*) in the 0.7.0
  release: jpackage said "Malformed \uxxxx encoding". It reads
  `wpsld-cli`'s launcher, with the new icon, from a properties file, where
  the icon's path `…\ui\src\icons\wpsld.ico` has `\u` as an escape.
  `ui/build.gradle` gives the icon's path with `/`, which Windows takes too.
- **File > Save as Attached Crate…**: choose a folder (empty or new;
  otherwise a warning, as it would mix with what is there), write the
  crate there as `ro-crate-metadata.json` (now the name has to be typed
  in Save As to attach it), and offer to copy the crate's files there
  too, if they are in another folder (in the background, as copying files
  in is), so that the crate becomes attached to that folder.
- **File > Recent**: the last 6 crates opened or saved, kept in the
  settings. A preference turns it off (and forgets the list), as the
  names and places of crates can be private.
- **Recover unsaved changes**, as Word and vim do: if wpsld is closed
  without saving, or crashes, the changes are offered again when it next
  starts.
  - While a crate has unsaved changes, write a copy of its JSON-LD in the
    background to wpsld's data folder (XDG data directory on Linux, the
    equivalents on Windows and macOS), at most every 10–15 seconds, as a
    crate may be large; delete it once saved, or closed without saving on
    purpose.
  - Several windows of wpsld, or several wpsld processes, may be open, so
    there may be several to recover: one file each, named so they don't
    clash, with which crate (if saved before) and when. At start, list
    those whose wpsld is no longer running, to recover, open beside the
    original, or discard.
  - Privacy: these copies hold the crate's metadata, e.g. names and
    e-mail addresses of people, outside the crate's own folder. A
    preference turns recovery off (and deletes the copies); say in the
    help where they are kept.
- **JSON-LD tab follows the selection**: when an entity is selected,
  highlight its object in the JSON-LD and scroll to it.
- **Icons in Add Entity's type chooser**: show each type's icon there too,
  at least in the OS/2 Warp style, if it doesn't get too busy.
- **Enumerations as drop-downs** (*done* for schema.org's): a property
  whose range is an Enumeration subtype offers its members as if they were
  entities of the crate, by their schema.org IRIs, e.g. `actionStatus`
  (ActionStatusType) offers ActiveActionStatus, CompletedActionStatus,
  FailedActionStatus and PotentialActionStatus, filtered by name while
  typing; other values are still allowed, as users may extend an
  enumeration. Left: a profile's own enumerations (e.g. LDaC's
  vocabularies), from the profile crate's terms.
- **Find entities (Edit > Find…, Ctrl+F)**: a dialog to search the
  crate's entities by their values and `@id`s, with tick-boxes for what
  to search (names, other values, `@id`s, nested objects; match case,
  whole words), listing the matches to go to. Perhaps Replace too, for
  values other than `@id`s: not `@id`s by default, neither of entities
  nor of nested objects, as renaming can merge entities and change
  references; if offered, check first and say what would happen (e.g.
  "15 entities would be merged"), and rewrite `#local` identifiers but
  never URLs. Matches hidden by the type chosen above the entity list
  are said to be, as for the filter below.
- **Filter the entity list**: a search field in the toolbar after Load
  Profile… and ?, filtering the entities shown (list or tree) by name,
  `@id` and maybe values as you type; with a type chosen, say at the end
  of the list what else matches, e.g. "Hidden: 15 entities of other
  types", to show them all.
- **Files' own metadata, what is left**: Metadata from the File… and
  Crate > Update File Details… read Office, OpenDocument, PDF, JPEG, PNG,
  TIFF, WebP and SVG files: names, descriptions, authors, keywords, dates,
  copyright, licences (also named in text, `SPDXLicenses.named`), sizes,
  the camera and where a photo was taken (`EmbeddedMetadata`,
  `PdfMetadata`). More formats with no new dependency (*done*, by
  metadata-extractor's `FileTypeDetector`: HEIC/HEIF, AVIF, GIF, BMP,
  PSD, EPS, raw formats, MP4 and MOV, with videos' title, author,
  creation date (QuickTime's with its offset, else the movie header's
  UTC), `duration`, size, phone and ISO 6709 place; test files made with
  ffmpeg, libheif, libavif, ImageMagick and exiftool). HEIF's own size
  is not used: it is the coded image's, before cropping and rotation.
  Found by the damaged-input tests: metadata-extractor 2.22.0 allocates
  for a movie's sample description's entry count, running out of memory
  on a damaged one; `MovieBoxes` refuses such movies first (to report
  upstream). MP4's own location (`©xyz`) is not read by
  metadata-extractor. Offering it when adding files (*done*, for Insert >
  Files and adding files of the folder as parts; dropping files in is
  not there yet): up to 5 files (200 MB together) read in the
  background, and if they say what their entities lack, a notice at the
  foot of the window ("“photo.jpg” has its own description, author…":
  Review…, or for several Fill in, as one undo); more or larger ones not
  read but offered ("Added 37 files… Read what they say…"), as Crate >
  Update File Details does. Nothing read is given until clicked (Fill
  in, an undo step of its own, "Metadata from Files"; Update File
  Details' sizes and formats at once, "Update File Details"), so that a
  read finishing never changes what is being typed; stopping offers what
  was read so far; jobs belong to the crate opened (not the Crate object,
  which undo replaces), and opening another cancels them, asking about
  those the user started (`FileJobs`, one pool of two threads for all);
  a reader left behind on two files still running is skipped until they
  end. A status strip of jobs at the foot of the window (*done*, `Jobs`,
  `JobsView`): the latest's progress and message, how many more, and
  Show… for a window of them all (progress, status lines such as files
  that couldn't be read, Cancel, Run in Background), for reading files,
  Check Web Availability and copying files in (which keeps its own
  window, brought up by Show…). As first planned: one background job
  with progress and Cancel (as copying files has), two files at a time
  each with its time limit, filling in only what entities lack (never
  where or the camera), a summary with the files that failed or took too
  long, one undo step. Results remembered by path, size and date
  modified, so nothing is read twice. Readers isolated: each on its own
  thread with a time limit, any Throwable (also LinkageError,
  StackOverflowError, OutOfMemoryError) caught and reported as a problem,
  never thrown at the window (*done*, `FileMetadata`, and reading in the
  background with progress and Cancel in both); damaged-input tests (cut
  short, garbage after the start bytes, huge lengths, deep nesting,
  oversized parts) as integration tests in their own GitHub workflow, as
  the online tests are (*done*, `./gradlew damagedTest`, a job of
  `integration-tests.yml` with the online tests). `exifData` as PropertyValues rather than one
  text; and JPEG 2000 is not planned (no library reads its metadata but
  jai-imageio-jpeg2000, whose JJ2000 licence is a problem).

- **A log for the app**: the Windows launcher has no console, and
  slf4j-nop dropped what Tika logged. *Done*: Java's own logging
  (`java.util.logging`) to the user's log folder (XDG state, Windows'
  `LOCALAPPDATA`, macOS `~/Library/Logs`), rotated at 20 MB, a set of
  logs for each wpsld running at once; SLF4J through slf4j-jdk14, PDFBox's
  Commons Logging and `System.Logger` (wpsld, JavaFX, the JDK's HTTP
  client errors) all to it; Preferences > Logs for the level, the folder
  and clearing (by truncating, as another wpsld may be writing); failures
  shown only as messages (readers, web searches, tiles) logged with their
  causes. Log4j 2 was considered: none of the dependencies needs it (only
  Commons Logging would use it if present), and it adds 2.4 MB to the
  image; `log4j-jpl` and `log4j-slf4j2-impl` could take over later without
  changes to wpsld's code. Not yet: a Help > Report a problem that
  attaches the log.

- **Metadata readers as modules (proto-plugins)**: *done* for images
  (`readers-image`) and PDF (`readers-pdf`): lib's `MetadataReader`
  service, `FileMetadata` asking them all, each on its own thread with
  a time limit. Next: scientific formats (below) as a module too, and
  plugins found in a folder (see PLAN.md) rather than ui requiring the
  modules so that jlink links them in.
- **PDF metadata without PDFBox in the app (option 3)**: *done*, lib
  scans PDF, PostScript/EPS (and old `.ai`), PSD and InDesign files for
  their XMP packets (`XmpPackets`; a PDF's document packet is the one
  with `pdf:` terms, else its only one), and PDFBox is a reader module
  for the document information dictionary and compressed XMP. Left:
  PDFBox as an optional plugin rather than linked in (see PLAN.md;
  tried 13 November 2026, it works as an automatic module in a module
  layer of its own with java.desktop in the boot layer), and packets in
  other formats (MP4/MOV's `uuid` box, by FileTypeDetector, above).
- **Which formats real crates have**: survey the files of LDaCA's
  collections (their `encodingFormat`s, PRONOM ids and extensions, from
  the members' crates, e.g. Mitchell and Delbridge's WAV recordings,
  `fmt/141`, and ICE-AUS's transcripts) and of ROHub's research objects,
  to see which our metadata readers read, which they could (and with
  which library), and which matter most next.
- **Metadata of scientific formats**: global attributes by the CF and
  ACDD conventions map onto the file's or dataset's properties: `title`
  (name), `summary` (description), `creator_name`/`creator_email`
  (author), `institution` (publisher), `license`, `keywords`,
  `date_created`, `time_coverage_start`/`_end` (temporalCoverage),
  `geospatial_lat_min`… (spatialCoverage, a Place with a box). Formats:
  HDF5 and NetCDF-4 with jHDF (0.14.0, MIT, pure Java, about 1 MB with
  commons-lang3, lz4-java and compress-lzf; not the HDF Group's, which
  needs native libraries); NetCDF-3 classic, FITS (80-character header
  cards: OBJECT, TELESCOP, INSTRUME, DATE-OBS, AUTHOR) and Zarr (JSON
  attributes) read by our own code; netcdf-java (GRIB and more) too big,
  a plugin if ever; Parquet's footer later. Also statistics packages'
  files, read for their dictionary only, by our own code (no maintained
  Java library; ReadStat, which R's haven and pyreadstat use, is C):
  - SPSS `.sav` and `.zsav` (only the data is compressed), as GNU PSPP's
    "System File Format" documents it: the header's product (e.g. "IBM
    SPSS Statistics 29"), creation date and time, file label and number
    of cases; each variable's name (also the long names), label, type,
    value labels (1 = "Male"…), missing values and measurement level
    (nominal, ordinal, scale); document records (notes, often what was
    done to the data); file and variable attributes (key-value); the
    encoding.
  - Stata `.dta` (format 117 and later, documented by StataCorp; older
    ones too if simple): dataset label, timestamp, variables' names,
    labels and value labels, notes (characteristics).
  - SAS `.sas7bdat`: undocumented, reverse-engineered; later, if asked.
- **Metadata of CWL workflows and tools** (`.cwl`), as the CWL user
  guide recommends writing it
  (https://www.commonwl.org/user_guide/topics/metadata-and-authorship.html):
  extension fields with prefixes from the document's `$namespaces`
  (usually `s: https://schema.org/` and `edam: http://edamontology.org/`),
  else full IRIs; so read by expanding them, not by fixed names. Its
  examples give `label` (the name) and `doc` (the description);
  `s:author` and `s:contributor` (`class: s:Person` with `s:identifier`,
  an ORCID iD, also as `http://orcid.org/…`, `s:email` as `mailto:` and
  `s:name`); `s:citation` (a DOI, e.g. `https://dx.doi.org/…`);
  `s:codeRepository`; `s:dateCreated`; `s:license` (an SPDX URL);
  `s:keywords` (EDAM topics, `edam:topic_0091`); `s:programmingLanguage`;
  and each input's and output's `label`, `doc` and `format` (EDAM
  formats, e.g. `edam:format_2572`, BAM).
  - Into the crate as the Workflow RO-Crate profile has it: the file a
    `File`, `SoftwareSourceCode` and `ComputationalWorkflow` (for `class:
    Workflow`; a `CommandLineTool` perhaps `SoftwareApplication`), with
    `programmingLanguage` the CWL `ComputerLanguage` entity (`#cwl`, its
    `version` from `cwlVersion`); people as Person entities by their ORCID
    iDs (written as `ORCID.repair` does, merged with the crate's), the
    citation by its DOI (as `DOI`), the licence by its SPDX IRI (as
    `SPDXLicenses`), keywords as EDAM `DefinedTerm`s; inputs and outputs as
    `FormalParameter`s (`input`/`output`), their formats as
    `encodingFormat` EDAM IRIs. Offered as Metadata from the File… and
    Update File Details… offer what files say, never given unasked.
  - Carry forward the other annotations too, those the guide doesn't
    prescribe: any field with a `$namespaces` prefix or a full IRI, on the
    document or an input or output, as a property of its entity by the
    expanded IRI: a schema.org term by the name the RO-Crate context gives
    it (`s:funder` as `funder`), others as their absolute IRIs (as RO-Crate
    allows terms outside its context, ideally with a definition, see
    "Unknown types and properties"); values as they are, IRIs and CURIEs
    as references, objects with a `class` as entities of that type.
    CWL's own fields (`hints`, `requirements`, `inputBinding`…) stay out:
    they are the workflow, not about it.
  - Packed workflows (`$graph`, the `#main` one), and JSON as well as
    YAML. YAML needs a parser `lib` doesn't have: a reader module of its
    own (as `readers-image`), e.g. with Jackson's YAML (SnakeYAML, about
    0.4 MB), safely (no aliases' expansion bombs, no types made, a size
    limit) and with the damaged-input tests, as CWL files come from
    anywhere. Also for `wpsld-cli`, once it updates file details.
- **Where a photo was taken, named**: now GPS gives a Place "Where
  photo.jpg was made" with its point (only on purpose). Also:
  - Name it by GeoNames' nearest place to the point (`findNearbyPlaceName`,
    with the GeoNames username Preferences already has; online, so shown
    to confirm), linked as GeoNames' place is now; or reuse a Place of
    the crate at (about) that point.
  - Read location written as text: XMP `photoshop:City`, `State`,
    `Country`, `Iptc4xmpCore:Location` (sub-location), IPTC
    Sub-location, City, Province-State, Country-PrimaryLocationName: a
    Place's name and address even without GPS, and a better GeoNames
    search.
  - GPS altitude (the Geometry's or GeoCoordinates' `elevation`), and its
    UTC date and time (GPSDateStamp, GPSTimeStamp): a better
    `dateCreated` when the camera's clock has no offset.

- **Variables of tabular files, `variableMeasured`**, compatible with
  Science-on-Schema's Dataset guide
  (https://github.com/ESIPFed/science-on-schema.org/blob/main/guides/Dataset.md),
  as RO-Crate says nothing of it. Their Dataset is our File (e.g.
  `data/counts.csv`), not the root. One PropertyValue per column or
  variable, an entity of its own (`#…`, as the crate is flattened), in
  their tiers: `name` (the column's label), `alternateName` and
  `description`; `propertyID` (an IRI defining it, e.g. a CF standard
  name, chosen by hand otherwise); for numbers `unitText`, `unitCode`
  (an IRI, e.g. QUDT), `minValue`, `maxValue`, `measurementTechnique`.
  - R's `.RData`/`.rda` (and `.rds`): no title, author or licence, but
    named objects whose data frames give columns: names, types (numeric,
    factor with its levels, character, dates), number of rows, and labels
    where packages keep them (Hmisc's and haven's `label` attributes, as
    from SPSS, a `comment` attribute). R's serialisation format is
    documented (R Internals, "Serialization Formats"): XDR, compressed
    with gzip, bzip2 or xz, starting `RDX2`/`RDX3`; no Java library reads
    it that isn't GPL (Renjin), so a small reader of our own, in the
    statistics module, with the damaged-input tests.
  - CSV and TSV: the header row's names, each column's kind (number,
    date, text) and for numbers their minimum and maximum, by reading the
    file (in the background, as files may be large); with CSVW metadata
    beside it (`csv-metadata.json`, `<file>-metadata.json`) its titles,
    descriptions, datatypes and units instead.
  - XLSX (with the zip file system, no POI) and ODS: each sheet's first
    row as names (`xl/sharedStrings.xml`, `xl/worksheets/sheet1.xml`),
    the same kinds and ranges; several sheets as several groups.
  - SPSS, Stata, NetCDF and HDF5 (above): their variables with labels,
    units and value labels.
  - Where they go: schema.org gives `variableMeasured` to Dataset, not
    MediaObject, but a File must not also be typed Dataset, which in
    RO-Crate is a folder (a path `@id`). Instead, as DCAT does, a
    Dataset of its own beside the files, e.g. `#count-days` with `name`,
    `description`, `variableMeasured` and `distribution` linking the
    Files (typed File and DataDownload, which `distribution` takes and is
    a MediaObject): one Dataset for the same table in several files, e.g.
    workshop8's `data/exports/csv/count_days.csv` and
    `data/exports/parquet/count_days.parquet`. Its `#` id keeps it out of
    the folder tree; the root mentions it. Offered when reading a
    tabular file's variables: a new such Dataset, or one the crate has.
    Check how RO-Crate 1.3 and its validators take a Dataset whose `@id`
    is not a folder, and say so in the help.
  - Spatial coverage: Science-on-Schema writes a GeoShape `box` ("south
    west north east") or GeoCoordinates, RO-Crate 1.3 a Geometry with
    WKT; write what RO-Crate says, perhaps both.
  - The form: variables as a table to edit (name, description, unit,
    min, max) rather than one form per PropertyValue.
- **Key-value metadata as PropertyValues**: what has no schema.org
  property, as PropertyValue entities (`name`, `value`, `unitText`,
  `propertyID` where a convention defines it): a scientific file's other
  global attributes on `additionalProperty`; its variables on
  `variableMeasured` (`long_name` as description, `units`, CF
  `standard_name` as propertyID); a photo's camera and settings on
  `exifData` (now one text). Offered as one choice per group in the
  dialog (e.g. "12 attributes"), not one per value.
- **Upgrade dependencies, one at a time**, e.g. for security fixes:
  PDFBox, metadata-extractor and Tika parse files from anywhere, so keep
  them current. One dependency per commit: bump it, run all the tests,
  check the app image (`podman build`) and its THIRD-PARTY-NOTICES.txt
  (version, and NOTICE or licence changes), and watch for one pulling in
  another's newer version (as Tika 4.2.0 did commonmark 0.31.0 over our
  0.24.0, now aligned). *Done 16 November 2026*, each with the whole
  build and the image's modules checked: Jackson 2.23.0 (was 2.22.4),
  commonmark 0.32.0 (was 0.31.0, Tika's; Tika's strikethrough extension
  constrained to the same), JUnit 4.13.2 (was 4.13). Not yet: SLF4J
  2.1.0-alpha1, JavaFX 28 (early access); JUnit 5 some day. Current: Tika
  4.2.0, PDFBox 3.0.8, metadata-extractor 2.22.0, Ikonli 12.4.0, TestFX
  4.0.18, JMustache 1.16, picocli 4.7.7. Perhaps
  Dependabot or Renovate to say so, still merged one at a time.

## To check on Windows and macOS

Built and tested on Linux only so far; the tests that need another system
skip or take the Linux path. Try in the Windows and macOS builds:
- **Saving**: SafeSave's atomic move over the metadata file (Windows has
  no hard links on FAT, and NTFS replaces by MoveFileEx); saving with
  the file open in another program; a folder without write access.
- **Upper and lower case**: an `@id` whose case differs from the file's
  (`Data.csv` for `data.csv`) is marked and reported; the test of it only
  runs where names are found ignoring case.
- **Show in Explorer / Finder**: `explorer.exe /select,` on a file, a
  folder, and paths with spaces and non-ASCII letters; `open -R` on macOS.
- **Watching the folder**: on macOS Java polls (every few seconds), so
  check that changes show and Refresh works; on Windows, network drives
  and OneDrive folders.
- **Copying files in**: from another drive, a full disk (e.g. a small USB
  stick), Cancel midway; file dates kept.
- **Tika and the runtime image**: formats found by content in the
  packaged app (the image includes Tika, checked in the Linux build).
