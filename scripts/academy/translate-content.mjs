import { existsSync, mkdirSync, readFileSync, renameSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { pathToFileURL } from "node:url";
import {
    ACADEMY_SOURCE_LANG,
    academyTranslationCatalogPath,
    canonicalAcademyRole,
    collectAcademyI18nFields,
    readAcademyTranslationCatalog,
} from "./academy-i18n.mjs";

const CONTENT_DIR = join(import.meta.dirname, "content");
const ALL_ROLES = [
    "operations", "partner", "parent", "teacher", "sales",
    "accountant", "reception", "academic", "hr", "gate-scanner",
];
const RETRANSLATE_LANGS = new Set(["sales", "accountant", "reception", "academic", "hr", "gate-scanner"]);
const KEEP_EXISTING_LANGS = ["en", "zh", "th", "id", "ms"];
const NEW_LANGS = ["fr", "es"];
const REPAIRED_LANGS = ["zh", "th", "id", "ms", "fr", "es"];
const AZURE_LANG = { zh: "zh-Hans" };
const MAX_BATCH_ITEMS = 50;
const MAX_BATCH_METERED_CHARS = 20_000;
const F0_METERED_CHARS_PER_MINUTE = 20_000;
const F0_MIN_REQUEST_INTERVAL_MS = 65_000;

const PRESERVED_TERMS = [
    "MoovPark Academy", "Center Workspace", "Consultation Inbox", "Teacher Assignments",
    "Tuition Plans", "My Payslip", "Job Category", "Job Post", "Admin Web",
    "MoovPark", "MoovPass", "Dashboard", "Catalog", "Inbox", "Students", "Classes",
    "Schedules", "Registrations", "Invoices", "Subscription", "Recruitment", "Teachers",
    "Staff", "Programs", "Courses", "Lessons", "Payroll", "Revenue", "Leaderboard",
];

function readDotEnv() {
    const file = join(import.meta.dirname, "..", "..", ".env");
    if (!existsSync(file)) return {};
    const out = {};
    for (const rawLine of readFileSync(file, "utf8").split(/\r?\n/)) {
        const line = rawLine.trim();
        if (!line || line.startsWith("#")) continue;
        const index = line.indexOf("=");
        if (index < 1) continue;
        const key = line.slice(0, index).trim();
        let value = line.slice(index + 1).trim();
        if ((value.startsWith('"') && value.endsWith('"')) || (value.startsWith("'") && value.endsWith("'"))) {
            value = value.slice(1, -1);
        }
        out[key] = value;
    }
    return out;
}

function escapeRegExp(value) {
    return value.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

const PRESERVED_TERM_PATTERN = new RegExp(
    `(?<![\\p{L}\\p{N}_])(?:${PRESERVED_TERMS.sort((a, b) => b.length - a.length).map(escapeRegExp).join("|")})(?![\\p{L}\\p{N}_])`,
    "gu",
);

function protectTokens(source) {
    const values = [];
    const marker = (value) => {
        // Lower-case intermediate marker deliberately does not match the later
        // all-caps token rule before it is converted to a notranslate span.
        const key = `mpxq${String(values.length).padStart(4, "0")}qxm`;
        values.push({ key, value });
        return key;
    };
    const marked = String(source)
        .replace(/`[^`\n]+`/gu, marker)
        .replace(/https?:\/\/[^\s)\]}]+/gu, marker)
        .replace(/\/(?:admin|academy)(?:\/[A-Za-z0-9._~!$&'()*+,;=:@%-]*)*(?:\?[A-Za-z0-9._~!$&'()*+,;=:@/?%-]*)?/gu, marker)
        .replace(/\b[A-Z][A-Z0-9_]{1,}\b/gu, marker)
        .replace(PRESERVED_TERM_PATTERN, marker);
    let text = marked
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#39;");
    for (const [index, { key, value }] of values.entries()) {
        const escapedValue = value
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
        text = text.replace(key, `<span class="notranslate" data-mp-token="${index}">${escapedValue}</span>`);
    }
    return {
        text,
        restore(translated) {
            let restored = String(translated);
            for (const [index, { key, value }] of values.entries()) {
                const pattern = new RegExp(`<span\\b[^>]*\\bdata-mp-token=(?:["']${index}["']|${index})[^>]*>[\\s\\S]*?<\\/span>`, "giu");
                const matches = restored.match(pattern) ?? [];
                const count = matches.length;
                if (count !== 1) throw new Error(`Translator changed protected token ${key} (found ${count})`);
                restored = restored.replace(pattern, value);
            }
            return restored
                .replace(/&#(\d+);/g, (_, code) => String.fromCodePoint(Number(code)))
                .replace(/&#x([0-9a-f]+);/gi, (_, code) => String.fromCodePoint(Number.parseInt(code, 16)))
                .replace(/&quot;/g, '"')
                .replace(/&#39;|&apos;/g, "'")
                .replace(/&lt;/g, "<")
                .replace(/&gt;/g, ">")
                .replace(/&amp;/g, "&");
        },
    };
}

function countMatches(text, pattern) {
    return String(text).match(pattern)?.length ?? 0;
}

function assertMarkdownStructure(source, translated, where, lang) {
    const checks = [
        ["H2/H3 headings", /^#{2,3}\s/gmu],
        ["bullet rows", /^\s*[-*]\s/gmu],
        ["numbered rows", /^\s*\d+\.\s/gmu],
        ["backticks", /`/gu],
    ];
    for (const [label, pattern] of checks) {
        const expected = countMatches(source, pattern);
        const actual = countMatches(translated, pattern);
        if (actual !== expected) {
            throw new Error(`${where}.${lang} changed Markdown ${label}: expected ${expected}, got ${actual}`);
        }
    }
}

function targetsFor(role, mode) {
    if (mode === "new-langs") return NEW_LANGS;
    if (mode === "repair-existing") {
        if (role === "operations") return REPAIRED_LANGS;
        return RETRANSLATE_LANGS.has(role) ? ["zh", "th", "id", "ms"] : [];
    }
    return RETRANSLATE_LANGS.has(role) ? REPAIRED_LANGS : NEW_LANGS;
}

function chunks(items, targetCount) {
    const out = [];
    let current = [];
    let meteredChars = 0;
    for (const item of items) {
        const itemMeteredChars = item.protected.text.length * targetCount;
        if (itemMeteredChars > MAX_BATCH_METERED_CHARS) {
            throw new Error(`${item.path} is too large for one Azure Translator request (${itemMeteredChars} metered chars)`);
        }
        if (current.length && (current.length >= MAX_BATCH_ITEMS || meteredChars + itemMeteredChars > MAX_BATCH_METERED_CHARS)) {
            out.push(current);
            current = [];
            meteredChars = 0;
        }
        current.push(item);
        meteredChars += itemMeteredChars;
    }
    if (current.length) out.push(current);
    return out;
}

function sleep(ms) {
    return new Promise((resolve) => setTimeout(resolve, ms));
}

async function translateBatch(batch, targets, config) {
    const query = new URLSearchParams({ "api-version": "3.0", from: ACADEMY_SOURCE_LANG, textType: "html" });
    for (const lang of targets) query.append("to", AZURE_LANG[lang] ?? lang);
    const url = `${config.endpoint.replace(/\/$/, "")}/translate?${query}`;
    let lastError;
    for (let attempt = 1; attempt <= 8; attempt++) {
        let retryAfterMs = 0;
        try {
            const response = await fetch(url, {
                method: "POST",
                headers: {
                    "Content-Type": "application/json; charset=UTF-8",
                    "Ocp-Apim-Subscription-Key": config.key,
                    "Ocp-Apim-Subscription-Region": config.region,
                },
                body: JSON.stringify(batch.map((item) => ({ Text: item.protected.text }))),
            });
            if (!response.ok) {
                const detail = (await response.text()).slice(0, 300);
                const error = new Error(`Azure Translator HTTP ${response.status}: ${detail}`);
                if (response.status !== 429 && response.status < 500) throw error;
                lastError = error;
                if (response.status === 429) {
                    const retryAfterSeconds = Number(response.headers.get("retry-after"));
                    retryAfterMs = Number.isFinite(retryAfterSeconds)
                        ? Math.max(65_000, retryAfterSeconds * 1_000)
                        : 65_000;
                }
            } else {
                const body = await response.json();
                if (!Array.isArray(body) || body.length !== batch.length) {
                    throw new Error(`Azure Translator returned ${body?.length ?? "invalid"} rows for ${batch.length} inputs`);
                }
                return body.map((row, index) => {
                    const translated = {};
                    for (const result of row.translations ?? []) {
                        const lang = String(result.to).startsWith("zh") ? "zh" : result.to;
                        const restored = batch[index].protected.restore(result.text);
                        assertMarkdownStructure(batch[index].source, restored, batch[index].path, lang);
                        translated[lang] = restored;
                    }
                    for (const lang of targets) {
                        if (!translated[lang]?.trim()) throw new Error(`${batch[index].path}.${lang} was not returned by Azure Translator`);
                    }
                    return translated;
                });
            }
        } catch (error) {
            lastError = error;
            if (attempt === 8) break;
        }
        await sleep(Math.max(retryAfterMs, Math.min(30_000, 750 * 2 ** (attempt - 1))));
    }
    throw lastError;
}

function writeCatalog(role, entries) {
    const file = academyTranslationCatalogPath(role);
    mkdirSync(dirname(file), { recursive: true });
    const payload = {
        version: 1,
        role,
        sourceLang: ACADEMY_SOURCE_LANG,
        provider: "azure-translator",
        generatedAt: new Date().toISOString(),
        entries,
    };
    const temporary = `${file}.tmp`;
    writeFileSync(temporary, `${JSON.stringify(payload, null, 2)}\n`, "utf8");
    renameSync(temporary, file);
}

async function loadCourse(role) {
    const file = join(CONTENT_DIR, `${role}.mjs`);
    const module = await import(pathToFileURL(file).href + `?translate=${Date.now()}`);
    return module.default;
}

async function translateRole(role, config, dryRun, mode) {
    const course = await loadCourse(role);
    const fields = collectAcademyI18nFields(course);
    const targets = targetsFor(role, mode);
    const prior = readAcademyTranslationCatalog(role, { required: false });
    const entries = {};
    const pending = [];

    for (const { path, value } of fields) {
        const source = value[ACADEMY_SOURCE_LANG];
        if (typeof source !== "string" || !source.trim()) throw new Error(`${role}.${path}.vi is empty`);
        const old = prior?.entries?.[path];
        const translations = {};
        const sourceLangsToKeep = RETRANSLATE_LANGS.has(role) ? ["en"] : KEEP_EXISTING_LANGS;
        for (const lang of sourceLangsToKeep) {
            if (typeof value[lang] === "string" && value[lang].trim()) translations[lang] = value[lang];
        }
        if (old?.source === source) Object.assign(translations, old.translations);
        // New OPERATIONS fields may intentionally use the English authoring copy as
        // a temporary placeholder for the four legacy locales. Repair only those
        // identical placeholders; keep every existing translated field untouched.
        if (mode === "repair-existing" && role === "operations") {
            for (const lang of ["zh", "th", "id", "ms"]) {
                if (translations[lang] === translations.en && source !== translations.en) delete translations[lang];
            }
        }
        entries[path] = { source, translations };
        const missing = targets.filter((lang) => !translations[lang]?.trim());
        if (missing.length) {
            pending.push({ path, source, protected: protectTokens(source), missing });
        }
    }

    const billedChars = pending.reduce((sum, item) => sum + item.source.length * item.missing.length, 0);
    console.log(`${role}: fields=${fields.length} pending=${pending.length} billedChars=${billedChars}`);
    if (dryRun || !pending.length) {
        if (!dryRun) writeCatalog(role, entries);
        return { fields: fields.length, pending: pending.length, billedChars };
    }

    // A role normally has one target set. Group by missing-language signature so
    // resumed runs only request the exact translations still absent from cache.
    const groups = new Map();
    for (const item of pending) {
        const signature = item.missing.join(",");
        const group = groups.get(signature) ?? [];
        group.push(item);
        groups.set(signature, group);
    }
    for (const [signature, group] of groups) {
        const groupTargets = signature.split(",");
        const batches = chunks(group, groupTargets.length);
        for (const [batchIndex, batch] of batches.entries()) {
            const results = await translateBatch(batch, groupTargets, config);
            for (const [index, item] of batch.entries()) {
                Object.assign(entries[item.path].translations, results[index]);
            }
            writeCatalog(role, entries);
            console.log(`${role}: translated batch ${batchIndex + 1}/${batches.length} (${batch.length} fields -> ${signature})`);
            const meteredChars = batch.reduce((sum, item) => sum + item.source.length * groupTargets.length, 0);
            const throttleMs = Math.max(
                F0_MIN_REQUEST_INTERVAL_MS,
                Math.ceil((meteredChars / F0_METERED_CHARS_PER_MINUTE) * 60_000),
            );
            if (throttleMs > 0) await sleep(throttleMs);
        }
    }
    return { fields: fields.length, pending: pending.length, billedChars };
}

async function main() {
    const args = process.argv.slice(2);
    const dryRun = args.includes("--dry-run");
    const mode = args.includes("--new-langs-only")
        ? "new-langs"
        : args.includes("--repair-existing-only")
            ? "repair-existing"
            : "all";
    if (args.includes("--new-langs-only") && args.includes("--repair-existing-only")) {
        throw new Error("Choose only one translation phase flag");
    }
    const requested = args.filter((arg) => !arg.startsWith("--")).map(canonicalAcademyRole);
    const roles = requested.length ? requested : ALL_ROLES;
    for (const role of roles) {
        if (!ALL_ROLES.includes(role)) throw new Error(`Unsupported Academy role: ${role}`);
    }

    const dotEnv = readDotEnv();
    const config = {
        key: process.env.APP_AZURE_TRANSLATOR_KEY || dotEnv.APP_AZURE_TRANSLATOR_KEY,
        endpoint: process.env.APP_AZURE_TRANSLATOR_ENDPOINT || dotEnv.APP_AZURE_TRANSLATOR_ENDPOINT || "https://api.cognitive.microsofttranslator.com",
        region: process.env.APP_AZURE_TRANSLATOR_REGION || dotEnv.APP_AZURE_TRANSLATOR_REGION || "southeastasia",
    };
    if (!dryRun && !config.key) throw new Error("APP_AZURE_TRANSLATOR_KEY is not configured");

    let totalChars = 0;
    let totalPending = 0;
    for (const role of roles) {
        const result = await translateRole(role, config, dryRun, mode);
        totalChars += result.billedChars;
        totalPending += result.pending;
    }
    console.log(`Academy translation ${dryRun ? "dry run" : "complete"}: pendingFields=${totalPending} billedChars=${totalChars}`);
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
    main().catch((error) => {
        console.error(error.stack || error.message);
        process.exit(1);
    });
}
