/**
 * Lightweight, XSS-safe Markdown-to-HTML renderer for AI Copilot & Knowledge Base.
 * Escapes all raw HTML first, then formats fenced code blocks, headings, lists,
 * blockquotes, bold/italic, inline code, and line breaks.
 */
function escapeHtml(raw: string): string {
  return raw
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

function formatInline(text: string): string {
  return text
    .replace(/`([^`]+)`/g, '<code class="md-inline-code">$1</code>')
    .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
    .replace(/\*([^*]+)\*/g, '<em>$1</em>')
}

export function renderMarkdown(source: string): string {
  if (!source) return ''
  const escaped = escapeHtml(source.replace(/\r\n/g, '\n'))

  // 1. Extract fenced code blocks into placeholders
  const codeBlocks: string[] = []
  const withPlaceholders = escaped.replace(/```([\w-]*)\n([\s\S]*?)```/g, (_m, lang, code) => {
    const idx = codeBlocks.length
    const langTag = lang ? `<div class="md-code-lang">${lang}</div>` : ''
    codeBlocks.push(`<pre class="md-pre">${langTag}<code>${code.trimEnd()}</code></pre>`)
    return `@@CODE_BLOCK_${idx}@@`
  })

  // 2. Process line by line for headings, lists, blockquotes, horizontal rules, paragraphs
  const lines = withPlaceholders.split('\n')
  const out: string[] = []
  let inUl = false
  let inOl = false

  const closeLists = () => {
    if (inUl) {
      out.push('</ul>')
      inUl = false
    }
    if (inOl) {
      out.push('</ol>')
      inOl = false
    }
  }

  for (const rawLine of lines) {
    const line = rawLine.trim()
    if (!line) {
      closeLists()
      continue
    }

    if (/^@@CODE_BLOCK_\d+@@$/.test(line)) {
      closeLists()
      out.push(line)
      continue
    }

    if (/^---+$/.test(line)) {
      closeLists()
      out.push('<hr class="md-hr" />')
      continue
    }

    const hMatch = line.match(/^(#{1,4})\s+(.+)$/)
    if (hMatch) {
      closeLists()
      const level = hMatch[1].length
      out.push(`<h${level} class="md-h md-h${level}">${formatInline(hMatch[2])}</h${level}>`)
      continue
    }

    if (line.startsWith('&gt;')) {
      closeLists()
      const quoteText = line.replace(/^&gt;\s?/, '')
      out.push(`<blockquote class="md-quote">${formatInline(quoteText)}</blockquote>`)
      continue
    }

    const ulMatch = line.match(/^[-*•]\s+(.+)$/)
    if (ulMatch) {
      if (inOl) {
        out.push('</ol>')
        inOl = false
      }
      if (!inUl) {
        out.push('<ul class="md-list">')
        inUl = true
      }
      out.push(`<li>${formatInline(ulMatch[1])}</li>`)
      continue
    }

    const olMatch = line.match(/^\d+\.\s+(.+)$/)
    if (olMatch) {
      if (inUl) {
        out.push('</ul>')
        inUl = false
      }
      if (!inOl) {
        out.push('<ol class="md-list">')
        inOl = true
      }
      out.push(`<li>${formatInline(olMatch[1])}</li>`)
      continue
    }

    closeLists()
    out.push(`<p class="md-p">${formatInline(line)}</p>`)
  }
  closeLists()

  // 3. Restore fenced code blocks
  let html = out.join('')
  codeBlocks.forEach((block, idx) => {
    html = html.replace(`@@CODE_BLOCK_${idx}@@`, block)
  })
  return html
}
