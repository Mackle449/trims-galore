// Converts 1.21.1 data pack files to 1.20.1 in place; safe to run again (converted files stay as they are).
// Usage: node tools/convert-data-1.20.1.mjs <dir>...   (data folders: the mod's, the GameTests', playtest/datapacks;
// and assets/trimsgalore/dynamiclights)
// Moves the folders 1.20.1 names in the plural (a file that turns up in the old folder after a merge replaces its
// converted copy), rewrites what 1.20.1's parsers read differently, and drops the flow and bolt templates.
import { readFileSync, writeFileSync, readdirSync, mkdirSync, renameSync, rmSync, rmdirSync, existsSync } from 'node:fs';
import { join, dirname } from 'node:path';

// data/<namespace>/<old> -> data/<namespace>/<new>
const FOLDERS = [['recipe', 'recipes'], ['loot_table', 'loot_tables'], ['advancement', 'advancements'],
	['tags/item', 'tags/items'], ['tags/block', 'tags/blocks'],
	['structure', 'structures']];
// Templates 1.20.1 does not have.
const GONE = /(^|:)(flow|bolt)_armor_trim_smithing_template$/;
const GONE_FILE = /(^|\/)(flow|bolt)_[a-z_]*\.json$/;

/** SNBT for a JSON value. A list holds one number type: any fraction in it makes all its numbers doubles. */
function snbt(value, double = false) {
	if (Array.isArray(value)) {
		const doubles = value.some((v) => typeof v === 'number' && !Number.isInteger(v));
		return `[${value.map((v) => snbt(v, doubles)).join(',')}]`;
	}
	if (value && typeof value === 'object') {
		return `{${Object.entries(value).map(([k, v]) => `${string(k)}:${snbt(v)}`).join(',')}}`;
	}
	if (typeof value === 'string') return string(value);
	if (typeof value === 'boolean') return value ? '1b' : '0b';
	return double || !Number.isInteger(value) ? `${value}d` : `${value}`;
}
const string = (s) => `"${s.replace(/[\\"]/g, '\\$&')}"`;

/** An {@code {id, count, components}} stack: {@code {item, count, nbt}}. */
function stack({ id, components, ...rest }) {
	const out = { item: id, ...rest };
	if (components) {
		// A tuned dust names itself from its data (TrimmingDustItem); 1.20.1 has no item_name component.
		const { 'minecraft:item_name': _, ...ours } = components;
		out.nbt = snbt(ours);
	}
	return out;
}

// NeoForge's conditions become Fabric's (kept) and Forge's, which names the type "type" too.
function conditions(data) {
	const { 'neoforge:conditions': forge, ...rest } = data;
	return forge ? { 'fabric:load_conditions': rest['fabric:load_conditions'], conditions: forge, ...rest } : data;
}

function json(path, data) {
	if (/\/recipes\//.test(path)) {
		if (data.result?.id) data.result = stack(data.result);
	} else if (/\/advancements\//.test(path)) {
		if (data.display?.icon?.id) data.display.icon = stack(data.display.icon);
		for (const { conditions } of Object.values(data.criteria ?? {})) {
			for (const list of [conditions?.items, conditions?.ingredients]) {
				for (const predicate of list ?? []) {
					// 1.20.1's item predicate: "items" is a list of ids, a tag has its own key.
					if (typeof predicate.items !== 'string') continue;
					if (predicate.items.startsWith('#')) {
						predicate.tag = predicate.items.slice(1);
						delete predicate.items;
					} else {
						predicate.items = [predicate.items];
					}
				}
			}
		}
	} else if (/\/dynamiclights\//.test(path) && data.match?.predicates) {
		// LambDynamicLights 4.4.0 has no component predicates; its nbt match reads the same keys.
		data.match = { nbt: snbt(data.match.predicates) };
	} else if (/\/tags\//.test(path) && data.values) {
		data.values = data.values.filter((v) => !GONE.test(v.id ?? v));
	}
	return conditions(data);
}

function convert(path) {
	const posix = path.replaceAll('\\', '/');
	if (GONE_FILE.test(posix) && /\/recipes\//.test(posix)) {
		rmSync(path);
		console.log('deleted ' + path);
		return;
	}
	const before = readFileSync(path, 'utf8');
	if (!before.trim()) return;
	const newline = before.includes('\r\n') ? '\r\n' : '\n';
	const data = JSON.parse(before);
	const original = JSON.stringify(data);
	const converted = json(posix, data);
	if (JSON.stringify(converted) === original) return;
	writeFileSync(path, JSON.stringify(converted, null, '\t').replaceAll('\n', newline) + (before.endsWith('\n') ? newline : ''));
	console.log('converted ' + path);
}

function files(dir) {
	return readdirSync(dir, { withFileTypes: true }).flatMap((entry) => {
		const path = join(dir, entry.name);
		return entry.isDirectory() ? files(path) : [path];
	});
}

function removeEmpty(dir) {
	for (const entry of readdirSync(dir, { withFileTypes: true })) {
		if (entry.isDirectory()) removeEmpty(join(dir, entry.name));
	}
	if (!readdirSync(dir).length) rmdirSync(dir);
}

function move(root) {
	for (const path of files(root)) {
		let target = path.replaceAll('\\', '/');
		// Only data/<namespace>/<folder>: our own registries (data/<namespace>/trimsgalore/...) are not renamed.
		for (const [from, to] of FOLDERS) target = target.replace(new RegExp(`(/data/[^/]+/)${from}/`), `$1${to}/`);
		if (target === path.replaceAll('\\', '/')) continue;
		mkdirSync(dirname(target), { recursive: true });
		if (existsSync(target)) rmSync(target);
		renameSync(path, target);
		console.log(`moved ${path} -> ${target}`);
	}
	removeEmpty(root);
}

for (const dir of process.argv.slice(2)) {
	move(dir);
	if (existsSync(dir)) files(dir).filter((f) => f.endsWith('.json')).forEach(convert);
}
