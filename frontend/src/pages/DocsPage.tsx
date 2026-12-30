import { useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { ArrowLeft, ArrowRight, BookOpen, Menu, Search, X } from 'lucide-react';
import { BrandMark } from '../components/BrandMark';

interface DocEntry {
  id: string;
  category: string;
  title: string;
  content: string;
}

const rawModules = import.meta.glob<string>(
  [
    '../../../docs/**/*.md',
    '!../../../docs/security/security-limitations.md',
    '!../../../docs/quality/**',
  ],
  {
    query: '?raw',
    import: 'default',
    eager: true,
  }
);

// Keep internal owner-only audit reports private from the public /docs portal
const HIDDEN_FROM_PUBLIC = new Set([
  'security/security-limitations.md',
  'quality/production-readiness-assessment.md',
  'quality/legal-documentation-audit.md',
  'quality/known-limitations.md',
]);

const CATEGORY_ORDER = [
  'Overview',
  'Product',
  'Architecture',
  'API',
  'Database',
  'Technical',
  'Security',
  'Deployment',
  'Development',
  'Reference',
];

function formatCategory(folder: string): string {
  if (!folder) return 'Overview';
  if (folder.toLowerCase() === 'api') return 'API';
  return folder.charAt(0).toUpperCase() + folder.slice(1);
}

function formatTitle(fileName: string, content: string): string {
  const h1 = content.match(/^#\s+(.+)$/m);
  if (h1?.[1]) return h1[1].trim();
  return fileName
    .replace(/\.md$/i, '')
    .replace(/-/g, ' ')
    .replace(/\b\w/g, (c) => c.toUpperCase());
}

function resolveDocId(currentId: string, href: string): string | null {
  if (/^(https?:|mailto:|#)/i.test(href)) return null;
  const clean = href.split('#')[0];
  if (!clean.endsWith('.md')) return null;

  const baseParts = currentId.split('/').slice(0, -1);
  for (const seg of clean.split('/')) {
    if (!seg || seg === '.') continue;
    if (seg === '..') baseParts.pop();
    else baseParts.push(seg);
  }
  return baseParts.join('/');
}

function parseDocs(): DocEntry[] {
  const list: DocEntry[] = Object.entries(rawModules)
    .map(([rawPath, content]) => {
      const normalized = rawPath.replace(/\\/g, '/');
      const rel = normalized.split('/docs/')[1] ?? normalized;
      const parts = rel.split('/');
      const fileName = parts[parts.length - 1];
      const folder = parts.length > 1 ? parts[0] : '';
      return {
        id: rel,
        category: formatCategory(folder),
        title: formatTitle(fileName, content),
        content,
      };
    })
    .filter((d) => !HIDDEN_FROM_PUBLIC.has(d.id));

  return list.sort((a, b) => {
    const ca = CATEGORY_ORDER.indexOf(a.category);
    const cb = CATEGORY_ORDER.indexOf(b.category);
    const catCmp = (ca === -1 ? 99 : ca) - (cb === -1 ? 99 : cb);
    if (catCmp !== 0) return catCmp;
    if (a.id === 'README.md') return -1;
    if (b.id === 'README.md') return 1;
    return a.title.localeCompare(b.title);
  });
}

function renderInline(
  text: string,
  currentId: string,
  docsById: Set<string>,
  onSelectDoc: (id: string) => void
): React.ReactNode[] {
  const pattern = /(\*\*[^*]+\*\*|`[^`]+`|\[[^\]]+\]\([^)]+\))/g;
  const parts = text.split(pattern);
  return parts.map((part, idx) => {
    if (part.startsWith('**') && part.endsWith('**')) {
      return (
        <strong key={idx} className="font-semibold text-[#0E0F10]">
          {part.slice(2, -2)}
        </strong>
      );
    }
    if (part.startsWith('`') && part.endsWith('`')) {
      return (
        <code
          key={idx}
          className="rounded bg-[#EAE6DC] px-1.5 py-0.5 font-mono text-[12.5px] text-[#0F4C3A]"
        >
          {part.slice(1, -1)}
        </code>
      );
    }
    const linkMatch = part.match(/^\[([^\]]+)\]\(([^)]+)\)$/);
    if (linkMatch) {
      const [, label, href] = linkMatch;
      const targetDoc = resolveDocId(currentId, href);
      if (targetDoc && docsById.has(targetDoc)) {
        return (
          <button
            key={idx}
            type="button"
            onClick={() => onSelectDoc(targetDoc)}
            className="cursor-pointer font-medium text-[#0F4C3A] underline decoration-[#0F4C3A]/40 underline-offset-2 hover:decoration-[#0F4C3A]"
          >
            {label}
          </button>
        );
      }
      if (targetDoc) {
        return <span key={idx} className="text-[#4B5056]">{label}</span>;
      }
      if (/^https?:|^mailto:/i.test(href)) {
        return (
          <a
            key={idx}
            href={href}
            target={href.startsWith('http') ? '_blank' : undefined}
            rel={href.startsWith('http') ? 'noreferrer' : undefined}
            className="font-medium text-[#0F4C3A] underline decoration-[#0F4C3A]/40 underline-offset-2 hover:decoration-[#0F4C3A]"
          >
            {label}
          </a>
        );
      }
      return <span key={idx}>{label}</span>;
    }
    return <span key={idx}>{part}</span>;
  });
}

function MarkdownView({
  content,
  currentId,
  docsById,
  onSelectDoc,
}: {
  content: string;
  currentId: string;
  docsById: Set<string>;
  onSelectDoc: (id: string) => void;
}) {
  const lines = content.replace(/\r\n/g, '\n').split('\n');
  const blocks: React.ReactNode[] = [];
  let i = 0;

  while (i < lines.length) {
    const line = lines[i];

    // Fenced code / diagram block
    if (line.trim().startsWith('```')) {
      const lang = line.trim().slice(3).trim();
      const codeLines: string[] = [];
      i++;
      while (i < lines.length && !lines[i].trim().startsWith('```')) {
        codeLines.push(lines[i]);
        i++;
      }
      i++;
      blocks.push(
        <div key={`code-${i}`} className="my-5 overflow-hidden rounded-md border border-[#0E0F10]/15 bg-[#121417]">
          {lang && (
            <div className="border-b border-white/10 px-4 py-1.5 font-mono text-[10.5px] uppercase tracking-[0.12em] text-[#9CA3AF]">
              {lang === 'mermaid' ? 'Architecture Diagram (Mermaid)' : lang}
            </div>
          )}
          <pre className="overflow-x-auto p-4 font-mono text-[12.5px] leading-relaxed text-[#E5E7EB]">
            <code>{codeLines.join('\n')}</code>
          </pre>
        </div>
      );
      continue;
    }

    if (!line.trim()) {
      i++;
      continue;
    }

    if (/^---+$/.test(line.trim())) {
      blocks.push(<hr key={`hr-${i}`} className="my-8 border-[#0E0F10]/12" />);
      i++;
      continue;
    }

    const heading = line.match(/^(#{1,4})\s+(.+)$/);
    if (heading) {
      const level = heading[1].length;
      const text = heading[2].trim();
      if (level === 1) {
        blocks.push(
          <h1 key={`h-${i}`} className="font-display text-3xl font-semibold tracking-[-0.03em] text-[#0E0F10] sm:text-4xl">
            {renderInline(text, currentId, docsById, onSelectDoc)}
          </h1>
        );
      } else if (level === 2) {
        blocks.push(
          <h2 key={`h-${i}`} className="mt-10 border-b border-[#0E0F10]/12 pb-2 font-display text-xl font-semibold tracking-[-0.02em] text-[#0E0F10]">
            {renderInline(text, currentId, docsById, onSelectDoc)}
          </h2>
        );
      } else {
        blocks.push(
          <h3 key={`h-${i}`} className="mt-6 font-display text-base font-semibold text-[#0E0F10]">
            {renderInline(text, currentId, docsById, onSelectDoc)}
          </h3>
        );
      }
      i++;
      continue;
    }

    if (line.trim().startsWith('>')) {
      const quoteLines: string[] = [];
      while (i < lines.length && lines[i].trim().startsWith('>')) {
        quoteLines.push(lines[i].trim().replace(/^>\s?/, ''));
        i++;
      }
      blocks.push(
        <blockquote
          key={`q-${i}`}
          className="my-5 border-l-2 border-[#0F4C3A] bg-[#EFECE4]/70 px-4 py-3 text-[13.5px] leading-relaxed text-[#373B40]"
        >
          {quoteLines.map((ql, qi) => (
            <p key={qi} className={qi > 0 ? 'mt-1.5' : ''}>
              {renderInline(ql, currentId, docsById, onSelectDoc)}
            </p>
          ))}
        </blockquote>
      );
      continue;
    }

    if (line.includes('|') && i + 1 < lines.length && /^\s*\|?[\s:|-]+\|[\s:|-]+\|?\s*$/.test(lines[i + 1])) {
      const splitRow = (row: string) =>
        row
          .trim()
          .replace(/^\|/, '')
          .replace(/\|$/, '')
          .split('|')
          .map((cell) => cell.trim());

      const headers = splitRow(line);
      i += 2;
      const rows: string[][] = [];
      while (i < lines.length && lines[i].includes('|') && lines[i].trim() !== '') {
        rows.push(splitRow(lines[i]));
        i++;
      }
      blocks.push(
        <div key={`tbl-${i}`} className="my-5 overflow-x-auto border border-[#0E0F10]/15 bg-white">
          <table className="w-full text-left text-[13px]">
            <thead className="border-b border-[#0E0F10]/15 bg-[#FAF9F6] font-mono text-[10.5px] uppercase tracking-[0.08em] text-[#4B5056]">
              <tr>
                {headers.map((h, hi) => (
                  <th key={hi} className="whitespace-nowrap px-4 py-2.5 font-medium">
                    {renderInline(h, currentId, docsById, onSelectDoc)}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody className="divide-y divide-[#EFECE6]">
              {rows.map((r, ri) => (
                <tr key={ri}>
                  {r.map((cell, ci) => (
                    <td key={ci} className="px-4 py-2.5 align-top text-[#373B40]">
                      {renderInline(cell, currentId, docsById, onSelectDoc)}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      );
      continue;
    }

    if (/^\s*[-*]\s+/.test(line)) {
      const items: string[] = [];
      while (i < lines.length && /^\s*[-*]\s+/.test(lines[i])) {
        items.push(lines[i].replace(/^\s*[-*]\s+/, ''));
        i++;
      }
      blocks.push(
        <ul key={`ul-${i}`} className="my-4 list-disc space-y-1.5 pl-5 text-[14.5px] leading-[1.7] text-[#373B40] marker:text-[#0F4C3A]">
          {items.map((item, ii) => (
            <li key={ii}>{renderInline(item, currentId, docsById, onSelectDoc)}</li>
          ))}
        </ul>
      );
      continue;
    }

    if (/^\s*\d+\.\s+/.test(line)) {
      const items: string[] = [];
      while (i < lines.length && /^\s*\d+\.\s+/.test(lines[i])) {
        items.push(lines[i].replace(/^\s*\d+\.\s+/, ''));
        i++;
      }
      blocks.push(
        <ol key={`ol-${i}`} className="my-4 list-decimal space-y-1.5 pl-5 text-[14.5px] leading-[1.7] text-[#373B40] marker:font-mono marker:text-[12.5px] marker:text-[#0F4C3A]">
          {items.map((item, ii) => (
            <li key={ii}>{renderInline(item, currentId, docsById, onSelectDoc)}</li>
          ))}
        </ol>
      );
      continue;
    }

    blocks.push(
      <p key={`p-${i}`} className="my-3 text-[14.5px] leading-[1.75] text-[#373B40]">
        {renderInline(line, currentId, docsById, onSelectDoc)}
      </p>
    );
    i++;
  }

  return <div>{blocks}</div>;
}

export function DocsPage() {
  const docs = useMemo(() => parseDocs(), []);
  const docsById = useMemo(() => new Set(docs.map((d) => d.id)), [docs]);
  const [searchParams, setSearchParams] = useSearchParams();
  const [query, setQuery] = useState('');
  const [sidebarOpen, setSidebarOpen] = useState(false);

  const activeId = searchParams.get('doc') || 'README.md';
  const activeIndex = Math.max(0, docs.findIndex((d) => d.id === activeId));
  const activeDoc = docs[activeIndex];
  const prevDoc = activeIndex > 0 ? docs[activeIndex - 1] : null;
  const nextDoc = activeIndex < docs.length - 1 ? docs[activeIndex + 1] : null;

  useEffect(() => {
    window.scrollTo(0, 0);
  }, [activeId]);

  const filteredDocs = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return docs;
    return docs.filter(
      (d) =>
        d.title.toLowerCase().includes(q) ||
        d.category.toLowerCase().includes(q) ||
        d.content.toLowerCase().includes(q)
    );
  }, [docs, query]);

  const grouped = useMemo(() => {
    const map = new Map<string, DocEntry[]>();
    filteredDocs.forEach((doc) => {
      const list = map.get(doc.category) ?? [];
      list.push(doc);
      map.set(doc.category, list);
    });
    return Array.from(map.entries());
  }, [filteredDocs]);

  const selectDoc = (id: string) => {
    const exists = docsById.has(id);
    setSearchParams({ doc: exists ? id : 'README.md' });
    setSidebarOpen(false);
  };

  return (
    <div className="min-h-screen bg-[#FAF9F6] text-[#0E0F10]">
      <header className="sticky top-0 z-30 border-b border-[#0E0F10]/12 bg-[#F5F2EB]">
        <div className="mx-auto flex h-16 max-w-[1440px] items-center justify-between px-5 sm:px-8">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setSidebarOpen((o) => !o)}
              aria-label="Toggle documentation menu"
              className="rounded-md border border-[#0E0F10]/15 p-1.5 text-[#0E0F10] lg:hidden"
            >
              {sidebarOpen ? <X className="h-4 w-4" /> : <Menu className="h-4 w-4" />}
            </button>
            <Link to="/" className="flex items-center gap-2.5 text-[15px] font-semibold tracking-[-0.025em]">
              <BrandMark size={20} />
              <span>NexERP</span>
            </Link>
            <span className="hidden font-mono text-[11px] uppercase tracking-[0.14em] text-[#0F4C3A] sm:inline">
              / Documentation
            </span>
          </div>

          <div className="flex items-center gap-5 font-mono text-[11px] uppercase tracking-[0.12em]">
            <Link to="/terms" className="hidden text-[#6B7076] hover:text-[#0E0F10] sm:inline">Terms</Link>
            <Link to="/privacy" className="hidden text-[#6B7076] hover:text-[#0E0F10] sm:inline">Privacy</Link>
            <Link to="/refund" className="hidden text-[#6B7076] hover:text-[#0E0F10] sm:inline">Refunds</Link>
            <Link
              to="/"
              className="inline-flex items-center gap-1.5 border border-[#0E0F10]/20 px-3 py-1.5 text-[#0E0F10] transition hover:border-[#0F4C3A] hover:text-[#0F4C3A]"
            >
              <ArrowLeft className="h-3.5 w-3.5" /> Home
            </Link>
          </div>
        </div>
      </header>

      <div className="mx-auto flex min-h-[calc(100vh-4rem)] max-w-[1440px]">
        <aside
          className={`${
            sidebarOpen ? 'block' : 'hidden'
          } fixed inset-x-0 top-16 bottom-0 z-20 overflow-y-auto border-r border-[#0E0F10]/10 bg-[#F0ECE3] p-5 lg:sticky lg:top-16 lg:block lg:h-[calc(100vh-4rem)] lg:w-72 lg:shrink-0 lg:px-5 lg:py-7`}
        >
          <div className="relative mb-6">
            <Search className="pointer-events-none absolute top-2.5 left-3 h-3.5 w-3.5 text-[#6B7076]" />
            <input
              type="search"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search documentation..."
              className="w-full rounded-md border border-[#D4D0C7] bg-white py-2 pr-3 pl-8 text-[13px] text-[#0E0F10] placeholder:text-[#8E9399] shadow-[0_1px_2px_rgba(14,15,16,0.04)] focus:border-[#0F4C3A] focus:outline-none"
            />
          </div>

          <nav aria-label="Documentation index" className="space-y-6 pb-12">
            {grouped.length === 0 ? (
              <p className="text-xs text-[#6B7076]">No documents match “{query}”.</p>
            ) : (
              grouped.map(([category, items]) => (
                <div key={category}>
                  <p className="mb-2 px-3 font-mono text-[10px] font-semibold uppercase tracking-[0.14em] text-[#6B7076]">
                    {category}
                  </p>
                  <ul className="space-y-0.5">
                    {items.map((item) => {
                      const active = activeDoc?.id === item.id;
                      return (
                        <li key={item.id}>
                          <button
                            type="button"
                            onClick={() => selectDoc(item.id)}
                            className={`w-full rounded-r-md border-l-2 px-3 py-1.5 text-left text-[13px] transition ${
                              active
                                ? 'border-[#0F4C3A] bg-[#FAF9F6] font-semibold text-[#0F4C3A]'
                                : 'border-transparent text-[#373B40] hover:border-[#0E0F10]/20 hover:bg-[#FAF9F6]/60'
                            }`}
                          >
                            {item.title}
                          </button>
                        </li>
                      );
                    })}
                  </ul>
                </div>
              ))
            )}
          </nav>
        </aside>

        <main className="min-w-0 flex-1 bg-[#FAF9F6] px-6 py-10 sm:px-12 lg:px-16 lg:py-12 pb-24">
          {activeDoc ? (
            <article className="mx-auto max-w-[780px]">
              <div className="mb-5 inline-flex items-center gap-2 rounded-full bg-[#ECF3F0] px-3 py-1 font-mono text-[10.5px] font-medium uppercase tracking-[0.12em] text-[#0F4C3A]">
                <BookOpen className="h-3.5 w-3.5" />
                <span>{activeDoc.category}</span>
              </div>

              <MarkdownView
                content={activeDoc.content}
                currentId={activeDoc.id}
                docsById={docsById}
                onSelectDoc={selectDoc}
              />

              {(prevDoc || nextDoc) && (
                <nav
                  aria-label="Adjacent documentation pages"
                  className="mt-14 grid grid-cols-1 gap-4 border-t border-[#0E0F10]/15 pt-8 sm:grid-cols-2"
                >
                  <div>
                    {prevDoc && (
                      <button
                        type="button"
                        onClick={() => selectDoc(prevDoc.id)}
                        className="group flex flex-col items-start text-left"
                      >
                        <span className="inline-flex items-center gap-1 font-mono text-[10.5px] uppercase tracking-[0.12em] text-[#6B7076]">
                          <ArrowLeft className="h-3 w-3" /> Previous
                        </span>
                        <span className="mt-1 font-display text-[15px] font-semibold text-[#0E0F10] group-hover:text-[#0F4C3A]">
                          {prevDoc.title}
                        </span>
                      </button>
                    )}
                  </div>
                  <div className="sm:text-right">
                    {nextDoc && (
                      <button
                        type="button"
                        onClick={() => selectDoc(nextDoc.id)}
                        className="group inline-flex flex-col items-end text-right"
                      >
                        <span className="inline-flex items-center gap-1 font-mono text-[10.5px] uppercase tracking-[0.12em] text-[#6B7076]">
                          Next <ArrowRight className="h-3 w-3" />
                        </span>
                        <span className="mt-1 font-display text-[15px] font-semibold text-[#0E0F10] group-hover:text-[#0F4C3A]">
                          {nextDoc.title}
                        </span>
                      </button>
                    )}
                  </div>
                </nav>
              )}
            </article>
          ) : (
            <p className="text-sm text-[#6B7076]">No documentation files found.</p>
          )}
        </main>
      </div>
    </div>
  );
}
