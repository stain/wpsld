# The arcp URI scheme: a practical guide

Notes for anything that makes, reads or resolves `arcp://` URIs: a tool
opening an RO-Crate from a ZIP, BagIt bag or `.eln` file, a converter
between attached and detached crates, a repository that keeps archives, or
an application that links between files of a package. RO-Crate itself only
says *when* to use arcp (see [arcp in RO-Crate](#arcp-in-ro-crate)); this
says *how*, from the specification, with checked test vectors and the
pitfalls found when implementing it.

## Status and references

arcp was never made an RFC: the latest Internet-Draft, `-03`, expired in
August 2018. It is a stable design that RO-Crate recommends, not a
standard; its draft is cited "as work in progress".

- **Internet-Draft**: S. Soiland-Reyes, M. Cáceres, *The Archive and
  Package (arcp) URI scheme*, draft-soilandreyes-arcp-03, 2018-02-05.
  [Datatracker](https://datatracker.ietf.org/doc/draft-soilandreyes-arcp/),
  [HTML](https://datatracker.ietf.org/doc/html/draft-soilandreyes-arcp-03),
  [text](https://www.ietf.org/archive/id/draft-soilandreyes-arcp-03.txt).
  Normative for everything below unless said otherwise. It replaced
  `draft-soilandreyes-app` (the "app" scheme it was inspired by).
- **Paper**: S. Soiland-Reyes, M. Cáceres, *The Archive and Package (arcp)
  URI scheme*, 2018 IEEE 14th International Conference on e-Science, at
  the Workshop on Research Objects (RO2018).
  [doi:10.1109/eScience.2018.00018](https://doi.org/10.1109/eScience.2018.00018);
  open versions: [s11.no/2018/arcp.html](https://s11.no/2018/arcp.html),
  [arXiv:1809.06935](https://arxiv.org/abs/1809.06935),
  [doi:10.5281/zenodo.1320264](https://doi.org/10.5281/zenodo.1320264)
  (an earlier version: [doi:10.5281/zenodo.1312582](https://doi.org/10.5281/zenodo.1312582)).
  The motivation, use cases and the same examples, informally.
- **`https://w3id.org/arcp`**: the scheme's permanent link.
- **RO-Crate 1.2/1.3**, appendix *Relative URIs*, section "Establishing a
  base URI inside a ZIP file", and *Data Entities*, "Referencing other
  RO-Crates" (item 4).

## Syntax

From the draft (section 3), in RFC 3986's ABNF:

```
arcp-URI       = arcp-scheme ":" arcp-specific [ "#" fragment ]
arcp-scheme    = "arcp"
arcp-specific  = "//" arcp-authority [ path-absolute ] [ "?" query ]
arcp-authority = uuid | ni | name | authority
uuid           = "uuid," UUID          ; RFC 4122
ni             = "ni," alg-val         ; RFC 6920
name           = "name," reg-name      ; RFC 3986 (ireg-name for IRIs)
```

- The `//` is required: `arcp:uuid,…` is not an arcp URI. "The authority
  of an arcp URI MUST be valid according to these productions"; the
  prefixed forms are tried before the plain `authority` fallback.
- The path is absolute; `/` is the archive's root, and a path ending in `/`
  is a directory. Use `/` between folders, and percent-encode each segment
  (RFC 3986); paths of an archive with no declared encoding MAY be taken as
  UTF-8. Keep the case of names as the archive has them.
- A query MAY be used, its meaning undefined; a fragment means what it
  means for the resource's media type.
- **Not specified**: case of the hex digits and prefixes, normalisation
  beyond path segments, and the case of `name` authorities. Write lower
  case, as the examples do, and compare authorities exactly.

## Choosing an authority

The authority says *which archive*; the path says *where in it*. Pick it by
what has to stay the same:

| Authority | Made from | Same URI when | Use for |
|---|---|---|---|
| `uuid,` version 4 | a random UUID | the same UUID is kept, e.g. written into the archive (BagIt's `External-Identifier`, an RO-Crate's `@base`) | a package with no place of its own; a temporary base while a crate is read |
| `uuid,` version 5 | the archive's location, a URL | the archive is loaded from the same URL again (its content may have changed) | a downloaded or local archive, so that opening it again gives the same identifiers |
| `ni,` | SHA-256 of the archive's bytes | the bytes are identical, wherever they are | a fixed, published archive; checking that what was fetched is what was meant |
| `name,` | an application or package name, preferably a DNS name you control | always, but only unique within one installation | installed applications and their resources (like `file:`, system-local) |

A version 5 UUID can be *confirmed* by anyone who knows the location, but
not reversed to it. An `ni` URI also gives `ni:///sha-256;…` and `nih:`
identifiers of the archive, and the resources in it may be assumed static.
Other UUID versions are not described by the draft.

### Making each

**Random** (draft 4.1): "SHOULD generate the v4 random UUID using a
suitable random number generator" (RFC 4086):
`arcp://uuid,32a423d6-52ab-47e3-a9cd-54f418a48571/`.

**Location-based** (draft 4.1): "SHOULD generate the v5 UUID using the URL
namespace `6ba7b811-9dad-11d1-80b4-00c04fd430c8` and an retrievable archive
URL". The name hashed is **the URL string as given**: the draft's example
and arcp-py pass it unchanged. RFC 4122's version 5 is SHA-1 of the 16
namespace bytes followed by the UTF-8 bytes of the name, with the version
and variant bits set.

**Hash-based** (draft 4.1, A.3): "SHOULD use the hash method `sha-256`
without truncation", written as RFC 6920's `alg-val`: `sha-256;` and the
base64url encoding (RFC 4648, `-` and `_`) of the 32 bytes of the digest,
without `=` padding (43 characters). The hash is of the archive's bytes,
not of its URL.

**Name-based**: `arcp://name,app.example.com/`, any RFC 3986 `reg-name`.

### Test vectors

Checked with Python's `uuid` and `hashlib`, which follow RFC 4122 and
FIPS 180-4:

| Input | arcp base |
|---|---|
| location `http://example.com/data.zip` (draft A.2) | `arcp://uuid,b7749d0b-0e47-5fc4-999d-f154abe68065/` |
| location `http://example.com/download/archive13.zip` (paper) | `arcp://uuid,d9f0b57d-0504-5e9a-abae-f5f2b8c49b94/` |
| location `file:///data/crate.zip` (not unique across computers: see Pitfalls) | `arcp://uuid,e37b4af0-544b-5d3a-a5e7-8a048a5ac7bc/` |
| location `file:/data/crate.zip` (the same file) | `arcp://uuid,f8ac723d-ebd1-5c90-b244-d7edfe2d7ac6/` |
| the bytes `Hello World!` (12 bytes, no newline; SHA-256 `7f83b165…6d9069`, draft A.3) | `arcp://ni,sha-256;f4OxZX_x_FO5LcGBSKHWXfwtSx-j1ncoSt3SABJtkGk/` |

And for resolving (draft A.1): against
`arcp://uuid,32a423d6-52ab-47e3-a9cd-54f418a48571/css/base.css`, the
reference `../../../outside.txt` resolves to
`arcp://uuid,32a423d6-52ab-47e3-a9cd-54f418a48571/outside.txt`, which is
then Not Found, not a file outside the archive.

## Using an arcp URI as a base

An archive's arcp base, ending in `/`, makes every path in it an absolute
URI: resolve relative references against it as RFC 3986 says, and make
them relative again by removing the base where an absolute URI starts with
it. As the base is unique, that is safe as a plain prefix test ("can safely
be achieved by search-replace", RO-Crate), but check that what is left is a
path: not empty, not starting with `/`, `#` or `?`, and without a `:` in its
first segment, where it would be read as a scheme.

The root of the archive is `/`. Where the content is in a folder of the
archive, the base is that folder's URI, still under the same authority:
BagIt's payload is `/data/` (draft A.4, and RO-Crate's tip on BagIt), and a
ZIP whose only top-level entry is a folder may have its root there (an
RO-Crate convention, not arcp's).

## Resolving to files in an archive

What the draft says an implementation that resolves arcp URIs SHOULD do
(4.3): Not Found for an unknown authority, or for a path that is not in the
archive; Gone for a known archive no longer available; the (uncompressed)
bytes for a file; a listing for a directory and for `/` (`text/uri-list`
MAY be used, with the directory's arcp URI as the common base). Duplicate
entries are undefined; writing through arcp URIs is not defined. With `ni`,
"SHOULD verify the checksum of the retrieved archive before resolving
individual arcp paths".

To map a path to an entry safely, which the draft's security section asks
for in outline (section 7):

1. **Normalise the path segments first** (RFC 3986 5.2.4, "Path Segment
   Normalization"), with `..` stopping at the root, as in the A.1 example.
2. **Percent-decode each segment separately**, after splitting on `/`, so
   that `%2F` can't make a new segment; refuse a decoded segment that is
   `.` or `..`, empty (except a trailing `/`), or contains `/`, `\`, NUL
   or other control characters, and a first segment that is a drive
   (`C:`).
3. **Look the result up among the archive's entries**, never by
   concatenating it onto a file system path. If files are extracted, check
   that each target is inside the destination after normalising, and
   refuse entries named with `..`, absolute paths or drive letters (zip
   slip).
4. **Don't follow links out of the archive**: "Implementations SHOULD
   detect such links and prevent outside access."
5. **Limit what is expanded**: entry count, sizes and the ratio of
   uncompressed to compressed size (zip bombs: "could contain compressed
   files that expand to fill all available disk space").
6. **Escape names when showing them**: crafted names may hold control
   characters (backspace), very long paths or Unicode look-alikes.
7. arcp URIs are identifiers, not access control: "should not be relied
   upon for access control or anonymisation". Cross-references between
   archives may call for same-origin checks (RFC 6454).

## Pitfalls

- **Java's `URI.resolve` and `URI.normalize` don't stop `..` at the root**:
  `arcp://uuid,…/css/base.css` resolving `../../../outside.txt` gives
  `arcp://uuid,…/../../outside.txt`, not `…/outside.txt`. Remove leading
  `..` segments yourself (other libraries differ too: test A.1).
- **Java's `UUID.nameUUIDFromBytes` is version 3 (MD5)**, not 5: write the
  SHA-1 version, and test it against A.2.
- **`java.net.URI` has no host for an arcp authority** (`getHost()` is
  null, as `uuid,…` is not a server name): use `getRawAuthority()`.
- **The location string decides the UUID**: `file:///data/crate.zip` (Java's
  `Path.toUri()`) and `file:/data/crate.zip` (`File.toURI()`) are the same
  file but different UUIDs, and so are URLs before and after redirects,
  with and without a query, or with different percent-encoding. The draft
  doesn't say which to use: choose one form (e.g. the URL the archive was
  finally retrieved from, as given, with its query), document it, and use
  it consistently.
- **A version 5 UUID of a `file:` URL without a host is not unique**:
  every computer with a file at `file:///tmp/crate.zip` makes the same one.
  Such a base is fine while a crate is only read, but not once it leaves
  the computer (written as `@id`s or `@base`, copied into another crate).
  The draft asks for "a retrievable archive URL", which a local file is
  not. For a local archive, make a random version 4 UUID instead, and
  remember it by the file's path if reopening should give the same base;
  add a host only if you have a truly unique one (a typical computer's host
  name is not: `localhost`, `DESKTOP-4F2K1`). A tool that never makes
  version 5 UUIDs from `file:` URLs can then read a base's version as what
  it is: 4 an anonymous identity, 5 a location on the web.
- **RO-Crate's example UUID is not random**: the appendix calls
  `b7749d0b-0e47-5fc4-999d-f154abe68065` "a randomly generated UUID", but it
  is the draft's version 5 UUID of `http://example.com/data.zip`. For a
  random base, make a version 4 one.
- **The paper's location example lacks the prefix**:
  `arcp://d9f0b57d-0504-5e9a-abae-f5f2b8c49b94/` should be
  `arcp://uuid,d9f0b57d-…/`; the UUID itself is right.
- **No padding in `ni`**: `sha-256;…=` is not what the draft's example or
  arcp-py write.

## arcp in RO-Crate

RO-Crate (1.2 and 1.3, appendix *Relative URIs*) recommends arcp for a
crate in a ZIP or other archive, which "may exist in a temporary file path
which should not determine its identifiers": parse it with a
"temporary/location-based UUID or hash-based (SHA256) base URI", so that
`/` is the RO-Crate Root and relative `@id`s become absolute in the graph;
write it back by relativizing against the same base. It also uses an arcp
`@base` to make a crate's identifiers absolute when detaching it, and an
arcp URI as the identifier of a referenced crate that is neither on the
web nor has a persistent identifier (*Data Entities*, "Referencing other
RO-Crates", item 4; the referencing entity then needs a
`subjectOf`/`distribution` saying where the metadata is).

As arcp URIs don't resolve on the web, a crate keeping them as `@id`s (not
only as a temporary `@base`) should say where the archive can be had.

## Implementations

- **arcp-py** ([GitHub](https://github.com/stain/arcp-py),
  [docs](https://arcp.readthedocs.io/), PyPI `arcp`): Python, Apache 2.0;
  latest release 0.2.1 (2020-02-12, alpha), no changes since. A library
  only, without archive handling (no `zipfile` or `urllib` integration), and
  0.2.1 has no command-line tool:
  - `arcp.generate`: `arcp_random(path="/", query=None, fragment=None,
    uuid=None)` (version 4), `arcp_uuid(uuid, path="/", …)`,
    `arcp_location(location, path="/", …, namespace=NAMESPACE_URL)`
    (version 5 of the string as given), `arcp_hash(bytes=b"", path="/", …,
    hash=None)` (SHA-256, or a `hashlib.sha256()` object fed as the archive
    is read), `arcp_name(name, path="/", …)`.
  - `arcp.parse`: `is_arcp_uri(uri)`, `parse_arcp(uri)` and `urlparse(uri)`,
    giving `prefix`, `name`, `uuid`, `ni`, `hash` and `ni_uri()`,
    `nih_uri()`, `ni_well_known()`.

  ```python
  >>> from arcp import *
  >>> arcp_location("http://example.com/data.zip", "/file.txt")
  'arcp://uuid,b7749d0b-0e47-5fc4-999d-f154abe68065/file.txt'
  >>> arcp_hash(b"Hello World!", "/folder/")
  'arcp://ni,sha-256;f4OxZX_x_FO5LcGBSKHWXfwtSx-j1ncoSt3SABJtkGk/folder/'
  ```
  A known bug: `arcp_random` with a UUID that is not version 4 raises a
  `TypeError` (its message's `%` has no placeholder) instead of its own
  error.
- **Without a library**, a version 5 UUID is `uuid.uuid5(uuid.NAMESPACE_URL,
  location)` in Python, and the `ni` value `base64.urlsafe_b64encode(
  hashlib.sha256(data).digest()).rstrip(b"=")`.

## What the draft leaves open

To decide, and document, in each implementation: which form of a location
is hashed (above); case and normalisation of authorities; how percent-
encoding maps to entry names; a file and a folder of the same name;
the root of an archive with a single top-level folder; media types of
resolved files; UUID versions other than 4 and 5; truncated hashes when
reading (the draft only discourages making them).
