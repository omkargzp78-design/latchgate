// Reproducible builder for LatchGate's offline SHA-256-hashed adult domain database.
// Output format ("LGAB" v1):
//   [0..3]   ASCII magic "LGAB"
//   [4..5]   uint16 BE format version (1)
//   [6..7]   uint16 BE reserved (0)
//   [8..11]  int32 BE domain hash count (N)
//   [12..15] int32 BE prefix bytes per hash (8 = 64-bit signed big-endian SHA-256 prefix)
//   [16..]   N sorted signed int64 BE values (ascending signed Long order for Arrays.binarySearch)
//
// Usage: node tools/build-adult-db.mjs <raw-hosts-dir> <out-bin> <out-notice>
import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";

const [, , rawDir, outBin, outNotice] = process.argv;
if (!rawDir || !outBin || !outNotice) {
  console.error("Usage: node tools/build-adult-db.mjs <raw-hosts-dir> <out-bin> <out-notice>");
  process.exit(1);
}

const DOMAIN_RE = /^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+$/;
const IPV4_RE = /^\d{1,3}(?:\.\d{1,3}){3}$/;
const SAFE_EXCLUSIONS = new Set([
  "localhost",
  "localdomain",
  "broadcasthost",
  "google.com",
  "youtube.com",
  "youtu.be",
  "wikipedia.org",
  "github.com",
  "android.com",
  "example.com",
  "whatsapp.com",
  "instagram.com",
  "facebook.com",
  "reddit.com",
  "x.com",
  "twitter.com",
  "tiktok.com",
  "snapchat.com",
  "apple.com",
  "microsoft.com",
  "duckduckgo.com",
  "brave.com",
  "mozilla.org"
]);

function normalizeDomain(raw) {
  let d = raw.trim().toLowerCase().replace(/\.+$/, "");
  if (d.startsWith("www.")) d = d.slice(4);
  if (!d || d.length > 253 || IPV4_RE.test(d) || SAFE_EXCLUSIONS.has(d)) return null;
  if (!DOMAIN_RE.test(d)) return null;
  return d;
}

function hash64Signed(domain) {
  const digest = crypto.createHash("sha256").update(domain, "utf8").digest();
  return digest.readBigInt64BE(0);
}

const files = fs.readdirSync(rawDir).filter((f) => f.endsWith(".hosts")).sort();
const seenDomains = new Set();
const skippedSafe = [];

for (const file of files) {
  const content = fs.readFileSync(path.join(rawDir, file), "utf8");
  for (const line of content.split(/\r?\n/)) {
    const clean = line.split("#")[0].trim();
    if (!clean) continue;
    const parts = clean.split(/\s+/);
    const candidate = parts.length >= 2 && (parts[0] === "0.0.0.0" || parts[0] === "127.0.0.1")
      ? parts[1]
      : parts.length === 1 ? parts[0] : "";
    if (!candidate) continue;
    const low = candidate.trim().toLowerCase().replace(/\.+$/, "").replace(/^www\./, "");
    if (SAFE_EXCLUSIONS.has(low)) {
      skippedSafe.push(low);
      continue;
    }
    const norm = normalizeDomain(candidate);
    if (norm) seenDomains.add(norm);
  }
}

// Compute unique signed 64-bit hashes and sort ascending (signed int64 order matches Java Arrays.binarySearch)
const hashSet = new Set();
for (const d of seenDomains) {
  hashSet.add(hash64Signed(d));
}
const sorted = Array.from(hashSet).sort((a, b) => (a < b ? -1 : a > b ? 1 : 0));

// Write LGAB v1 binary file
const headerSize = 16;
const buf = Buffer.alloc(headerSize + sorted.length * 8);
buf.write("LGAB", 0, 4, "ascii");
buf.writeUInt16BE(1, 4);
buf.writeUInt16BE(0, 6);
buf.writeInt32BE(sorted.length, 8);
buf.writeInt32BE(8, 12);
for (let i = 0; i < sorted.length; i++) {
  buf.writeBigInt64BE(sorted[i], headerSize + i * 8);
}

fs.mkdirSync(path.dirname(outBin), { recursive: true });
fs.writeFileSync(outBin, buf);

// Sanity verify mainstream domains are NOT present
const binSet = new Set(sorted);
for (const safe of ["google.com", "youtube.com", "wikipedia.org", "github.com", "example.com", "whatsapp.com", "android.com"]) {
  if (binSet.has(hash64Signed(safe))) {
    throw new Error(`Safety check failed: mainstream domain hash found for ${safe}`);
  }
}

const binSha = crypto.createHash("sha256").update(buf).digest("hex");
const dateStr = new Date().toISOString().slice(0, 10);
const notice = [
  "LatchGate Offline Adult Domain Hash Database (adult_domains.bin)",
  `Generated: ${dateStr}`,
  `Format: LGAB v1 (sorted 64-bit signed SHA-256 prefixes of normalized domains)`,
  `Unique domain hashes: ${sorted.length}`,
  `Binary size: ${buf.length} bytes`,
  `Binary SHA-256: ${binSha}`,
  "",
  "Upstream source:",
  "- StevenBlack/hosts porn-only extensions (bigdargon, brijrajparmar27, clefspeare13,",
  "  sinfonietta, sinfonietta-snuff, tiuxo)",
  "  Repository: https://github.com/StevenBlack/hosts (MIT License)",
  "",
  "Privacy & safety notes:",
  "- Domains are normalized (lowercased, leading www. stripped) and one-way hashed with",
  "  SHA-256 before packaging so no plaintext adult domain strings ship in the repository or APK.",
  "- Built-in mainstream exclusions prevent accidental blocking of core sites",
  "  (e.g., google.com, youtube.com, wikipedia.org, github.com, whatsapp.com).",
  "- This offline list cannot cover every newly registered adult domain; users can add custom",
  "  domains, allowlist overrides, or import local hosts files via Android's file picker."
].join("\n") + "\n";

fs.mkdirSync(path.dirname(outNotice), { recursive: true });
fs.writeFileSync(outNotice, notice, "utf8");

console.log(`Built ${outBin}: ${sorted.length} unique hashes, ${buf.length} bytes, sha256=${binSha}`);
console.log(`Source files processed: ${files.length}, safe exclusions skipped: ${skippedSafe.length}`);
