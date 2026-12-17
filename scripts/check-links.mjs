// Checks that every relative link in the project's Markdown files points to a file that exists, and that a
// "#section" part names a heading of that file. Web addresses are not checked, so the result never depends
// on the network. Run from the repository root: node scripts/check-links.mjs

// Read files and test whether they exist.
import { existsSync, readFileSync, statSync } from 'node:fs';
// Build file paths that work on Windows and Linux.
import path from 'node:path';
// Run git to get the list of files.
import { execFileSync } from 'node:child_process';

// Every Markdown file that git knows about, including new ones that are not committed yet (ignored files are left out).
const files = execFileSync('git', ['ls-files', '--cached', '--others', '--exclude-standard', '*.md'], { encoding: 'utf8' })
  .split('\n') // one file name per line
  .filter(Boolean); // drop the empty last line

// Removes code blocks and inline code: example links inside them are not real links.
const withoutCode = (text) => text.replace(/^```[\s\S]*?^```/gm, '').replace(/`[^`\n]*`/g, '``');

// The anchor names GitHub gives to the headings of a file.
function anchorsOf(file) {
  // Count repeated headings: the second "Usage" becomes "usage-1".
  const seen = new Map();
  // Code blocks are removed first so that "# comment" lines in them do not count as headings.
  const text = readFileSync(file, 'utf8').replace(/^```[\s\S]*?^```/gm, '');
  return new Set( // the set of all anchors of the file
    [...text.matchAll(/^#{1,6}\s+(.*)$/gm)].map((match) => { // every heading line
      // GitHub's rule: lower case, drop punctuation, spaces become hyphens.
      const slug = match[1].trim().toLowerCase().replace(/[^\p{L}\p{N}\s_-]/gu, '').replace(/\s/g, '-');
      const count = seen.get(slug) ?? 0; // how often this heading appeared before
      seen.set(slug, count + 1); // remember one more
      return count ? `${slug}-${count}` : slug; // repeated headings get a number
    }),
  );
}

// Everything that is wrong, collected so that one run shows all of it.
const problems = [];

for (const file of files) { // check every Markdown file
  // Links and images look like [text](target) or [text](target "title").
  for (const [, target] of withoutCode(readFileSync(file, 'utf8')).matchAll(/\]\(<?([^)\s>]+)>?(?:\s+"[^"]*")?\)/g)) {
    // Skip web addresses, e-mail addresses and editor links.
    if (/^[a-z][a-z0-9+.-]*:/i.test(target)) continue;
    // Split "path#section".
    const [linkPath, anchor] = target.split('#');
    // A link with only "#section" points into the same file.
    const full = linkPath ? path.join(path.dirname(file), decodeURIComponent(linkPath)) : file;
    if (!existsSync(full)) { // the linked file does not exist
      problems.push(`${file}: missing file ${target}`); // remember the broken link
      // Line anchors in code files (#L10) are not headings, so only Markdown targets are checked.
    } else if (anchor && full.endsWith('.md') && statSync(full).isFile() && !anchorsOf(full).has(decodeURIComponent(anchor))) {
      problems.push(`${file}: missing section ${target}`); // remember the wrong anchor
    }
  }
}

// Report and set the exit code, which makes CI fail when something is broken.
console.log(problems.length ? problems.join('\n') : `All relative links in ${files.length} Markdown files are fine.`);
process.exitCode = problems.length ? 1 : 0; // 1 = failure
