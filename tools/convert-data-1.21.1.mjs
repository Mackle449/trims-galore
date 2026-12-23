// Converts 26.3 data pack files to 1.21.1 in place; safe to run again (converted files stay as they are).
// Usage: node tools/convert-data-1.21.1.mjs <dir>...   (the data folders of the mod, the GameTests and playtest/datapacks)
// Models and item definitions under assets/ are not handled here (B2/B3).
import { readFileSync, writeFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';

const ingredient = (v) =>
	Array.isArray(v) ? v.map(ingredient)
	: typeof v === 'string' ? (v.startsWith('#') ? { tag: v.slice(1) } : { item: v })
	: v;

// Loot: 26.3 "modifier": {type} -> 1.21.1 "functions": [{function}].
function functions(node) {
	if (Array.isArray(node)) return node.map(functions);
	if (!node || typeof node !== 'object') return node;
	return Object.fromEntries(Object.entries(node).map(([key, value]) => key === 'modifier'
		? ['functions', [value].flat().map(({ type, ...rest }) => ({ function: type, ...rest }))]
		: [key, functions(value)]));
}

// 1.21.1 materials name one item and a bare palette name; the index only picks vanilla's icon override (0.05 = none).
const material = ({ palette_id, description }, path) => {
	const [namespace, palette] = palette_id.split(':');
	const name = palette.replace(/^trim\//, '');
	// Coal is the one material of ours: its item is vanilla's (charcoal comes through TrimMaterialsMixin).
	const item = namespace === 'trimsgalore' && name === 'coal' ? 'minecraft:coal' : `${namespace}:${name}`;
	return { asset_name: name, ingredient: item, item_model_index: 0.05, description };
};

// 1.21.1 patterns name their template item (26.3 took it from the smithing recipe).
const pattern = ({ asset_id, decal, description }, path) =>
	({ asset_id, template_item: `${asset_id.split(':')[0]}:test_template`, description, decal });

function json(path, data) {
	const p = path.replaceAll('\\', '/');
	if (p.includes('/recipe/')) {
		for (const field of ['template', 'base', 'addition']) if (field in data) data[field] = ingredient(data[field]);
		if (data.ingredients) data.ingredients = data.ingredients.map(ingredient);
		if (data.key) for (const k in data.key) data.key[k] = ingredient(data.key[k]);
		// 1.21.1's smithing_trim reads the pattern from the template item.
		if (data.type === 'minecraft:smithing_trim') delete data.pattern;
	} else if (p.includes('/trim_style/')) {
		data.additive = ingredient(data.additive);
	} else if (p.includes('/trim_material/') && data.palette_id) {
		return material(data, p);
	} else if (p.includes('/trim_pattern/') && !data.template_item) {
		return pattern(data, p);
	} else if (p.includes('/loot_table/')) {
		return functions(data);
	} else if (p.includes('/advancement/')) {
		// 1.21.1 reads item_name as a JSON string.
		const components = data.display?.icon?.components;
		const name = components?.['minecraft:item_name'];
		if (name && typeof name !== 'string') components['minecraft:item_name'] = JSON.stringify(name);
		const background = data.display?.background;
		if (background && !background.endsWith('.png')) {
			const [namespace, texture] = background.split(':');
			data.display.background = `${namespace}:textures/${texture}.png`;
		}
		for (const { trigger, conditions } of Object.values(data.criteria ?? {})) {
			if (trigger === 'minecraft:recipe_crafted' && conditions.recipes) {
				const [recipe, ...more] = [conditions.recipes].flat();
				if (more.length) throw new Error(`${path}: 1.21.1 recipe_crafted takes one recipe`);
				delete conditions.recipes;
				conditions.recipe_id = recipe;
			}
		}
	} else if (p.endsWith('pack.mcmeta') && data.pack.min_format) {
		return { pack: { description: data.pack.description, pack_format: 48 } };
	}
	return data;
}

// Command syntax the playtest functions use that 1.21.1 spells differently.
const quoted = (component) => `'${component.replaceAll('\\', '\\\\').replaceAll("'", "\\'")}'`;
const RESIN_AND_COPPER = /\{Slot:\d+b,id:"minecraft:(resin_brick|copper_(helmet|chestplate|leggings|boots))",count:\d+\},?/g;

/** The index just past the bracket that closes the one at {@code start}. */
function closing(text, start) {
	for (let i = start, depth = 0, string = false; i < text.length; i++) {
		if (text[i] === '\\') i++;
		else if (text[i] === '"') string = !string;
		else if (!string && '{['.includes(text[i])) depth++;
		else if (!string && '}]'.includes(text[i]) && --depth === 0) return i + 1;
	}
	throw new Error('unbalanced: ' + text.slice(start, start + 80));
}

/** Replaces the {...} or [...] after each {@code key} with {@code change(value)}. */
function rewrite(line, key, change) {
	for (let at = line.indexOf(key); at >= 0; at = line.indexOf(key, at + 1)) {
		const start = at + key.length;
		if (!'{['.includes(line[start])) continue;
		const end = closing(line, start);
		line = line.slice(0, at) + change(line.slice(start, end)) + line.slice(end);
	}
	return line;
}

const snbtTextToJson = (snbt) => snbt.replace(/([{,])(text|color|translate):/g, '$1"$2":');

function command(line) {
	if (line.startsWith('#')) return line;
	line = line.replace('gamerule advance_time ', 'gamerule doDaylightCycle ').replace('gamerule advance_weather ', 'gamerule doWeatherCycle ');
	// Armor stand armor: 26.3 equipment{head,...} -> 1.21.1 ArmorItems[feet, legs, chest, head].
	line = rewrite(line, 'equipment:', (equipment) => {
		const slots = {};
		for (let i = 1; i < equipment.length - 1;) {
			const colon = equipment.indexOf(':', i);
			const end = closing(equipment, colon + 1);
			slots[equipment.slice(i, colon)] = equipment.slice(colon + 1, end);
			i = end + 1;
		}
		return `ArmorItems:[${['feet', 'legs', 'chest', 'head'].map((s) => slots[s] ?? '{}').join(',')}]`;
	});
	// 1.21.1 lists hold one number type: a list with any double is all doubles.
	line = line.replace(/\[(-?[\d.]+d?(?:,-?[\d.]+d?)+)\]/g, (list, inner) => /d/.test(inner)
		? `[${inner.split(',').map((n) => n.endsWith('d') ? n : `${n}d`).join(',')}]` : list);
	line = rewrite(line, '"minecraft:item_name":', (name) => `"minecraft:item_name":${quoted(snbtTextToJson(name))}`);
	// Sign lines and display text are JSON strings on 1.21.1.
	line = rewrite(line, 'messages:', (list) => list.startsWith("['") ? `messages:${list}`
		: `messages:[${JSON.parse(list).map((s) => quoted(JSON.stringify(s))).join(',')}]`);
	if (line.includes('minecraft:text_display')) line = rewrite(line, ',text:', (text) => `,text:${quoted(snbtTextToJson(text))}`);
	// No resin or copper armor on 1.21.1; keep the chests' slots contiguous.
	if (RESIN_AND_COPPER.test(line)) {
		let slot = 0;
		line = line.replace(RESIN_AND_COPPER, '').replace(/,\]/g, ']').replace(/Slot:\d+b/g, () => `Slot:${slot++}b`);
	}
	return line;
}

function convert(path) {
	const before = readFileSync(path, 'utf8');
	const newline = before.includes('\r\n') ? '\r\n' : '\n';
	let after;
	if (path.endsWith('.mcfunction')) {
		after = before.split(newline).map(command).join(newline);
	} else {
		if (!before.trim()) return;
		const data = JSON.parse(before);
		const original = JSON.stringify(data);
		const converted = json(path, data);
		if (JSON.stringify(converted) === original) return;
		after = JSON.stringify(converted, null, '\t').replaceAll('\n', newline) + (before.endsWith('\n') ? newline : '');
	}
	if (after !== before) {
		writeFileSync(path, after);
		console.log('converted ' + path);
	}
}

function walk(dir) {
	for (const entry of readdirSync(dir, { withFileTypes: true })) {
		const path = join(dir, entry.name);
		if (entry.isDirectory()) walk(path);
		else if (/\.(json|mcmeta|mcfunction)$/.test(entry.name)) convert(path);
	}
}

process.argv.slice(2).forEach(walk);
